package org.example.service;

import org.example.dao.GenericDAO;
import org.example.entities.Categorie;
import org.example.entities.Commande;
import org.example.entities.CommandeProduit;
import org.example.entities.Produit;

import javax.persistence.EntityManager;
import javax.persistence.criteria.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Exercice de synthese : chiffre d'affaires par categorie sur un mois (Criteria API + agregation). */
public class RapportVentesService {

    public static final class LigneRapport {
        private final String categorie;
        private final BigDecimal chiffreAffaires;

        public LigneRapport(String categorie, BigDecimal chiffreAffaires) {
            this.categorie = categorie;
            this.chiffreAffaires = chiffreAffaires;
        }

        public String getCategorie() { return categorie; }
        public BigDecimal getChiffreAffaires() { return chiffreAffaires; }

        @Override
        public String toString() { return categorie + " : " + chiffreAffaires + " DH"; }
    }

    /** Rapport du mois precedent (par rapport a aujourd'hui). */
    public List<LigneRapport> rapportMoisPrecedent() {
        return chiffreAffairesParCategorie(YearMonth.now().minusMonths(1));
    }

    /**
     * SELECT c.nom, SUM(p.prix * cp.quantite)
     * FROM CommandeProduit cp JOIN cp.produit p JOIN p.categorie c JOIN cp.commande cmd
     * WHERE cmd.dateCommande BETWEEN :debut AND :fin GROUP BY c.nom ORDER BY c.nom
     */
    public List<LigneRapport> chiffreAffairesParCategorie(YearMonth mois) {
        LocalDate debut = mois.atDay(1);
        LocalDate fin = mois.atEndOfMonth();
        EntityManager em = GenericDAO.getEntityManagerFactory().createEntityManager();
        try {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Object[]> cq = cb.createQuery(Object[].class);
            Root<CommandeProduit> ligne = cq.from(CommandeProduit.class);
            Join<CommandeProduit, Produit> produit = ligne.join("produit");
            Join<Produit, Categorie> categorie = produit.join("categorie");
            Join<CommandeProduit, Commande> commande = ligne.join("commande");

            Expression<BigDecimal> prix = produit.get("prix");
            Expression<Integer> quantite = ligne.get("quantite");
            Expression<Number> montantLigne = cb.prod(prix, quantite);       // prix x quantite
            Expression<Number> total = cb.sum(montantLigne);                 // SUM(...)

            cq.multiselect(categorie.get("nom"), total)
                    .where(cb.between(commande.get("dateCommande"), debut, fin))
                    .groupBy(categorie.get("nom"))
                    .orderBy(cb.asc(categorie.get("nom")));

            List<LigneRapport> rapport = new ArrayList<>();
            for (Object[] row : em.createQuery(cq).getResultList()) {
                BigDecimal ca = new BigDecimal(row[1].toString()).setScale(2, RoundingMode.HALF_UP);
                rapport.add(new LigneRapport((String) row[0], ca));
            }
            return rapport;
        } finally {
            em.close();
        }
    }
}
