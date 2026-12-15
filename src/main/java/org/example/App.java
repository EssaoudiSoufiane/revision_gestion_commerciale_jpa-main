package org.example;

import org.example.entities.*;
import org.example.service.*;
import org.example.util.HibernateUtil;
import org.hibernate.LazyInitializationException;
import org.hibernate.Session;

import java.math.BigDecimal;
import java.util.List;

public class App {

    /** Les resultats sont re-affiches en fin d'execution, apres les logs SQL d'Hibernate. */
    private static final StringBuilder RESUME = new StringBuilder();

    private static void log(Object ligne) {
        System.out.println(ligne);
        RESUME.append(ligne).append(System.lineSeparator());
    }

    public static void main(String[] args) {
        // Permet a Hibernate 5.6 (ByteBuddy) de tourner sur un JDK recent (21/22)
        System.setProperty("net.bytebuddy.experimental", "true");

        DonneesDemo.charger();

        CrudService<Categorie, Long> catService = new CrudService<>(Categorie.class);
        ProduitService produitService = new ProduitService();
        CommandeService commandeService = new CommandeService();
        CrudService<User, Long> userService = new CrudService<>(User.class);

        log("\n===== 1. CRUD generique (GenericDAO + CrudService) =====");
        catService.getAll().forEach(c -> log("  " + c));
        Categorie info = catService.getAll().stream().filter(c -> c.getNom().equals("Informatique")).findFirst().orElseThrow();
        Categorie tmp = new Categorie("Jouets");
        catService.create(tmp);
        log("  create -> " + tmp);
        tmp.setNom("Jeux et jouets");
        log("  update -> " + catService.update(tmp));
        catService.delete(tmp);
        log("  delete -> nombre de categories = " + catService.count());

        log("\n===== 2. Named Queries =====");
        log("  Produit.findByCategorie(Informatique) : " + produitService.findByCategorie(info.getId()));
        log("  Produit.searchByLibelle('cl')          : " + produitService.searchByLibelle("cl"));

        log("\n===== 3. Criteria API (filtres optionnels) =====");
        log("  prix entre 100 et 600     : " + produitService.search(null, new BigDecimal("100"), new BigDecimal("600")));
        log("  libelle 'c' et prix <= 50 : " + produitService.search("c", null, new BigDecimal("50")));

        log("\n===== 4. Pagination (3 produits par page) =====");
        long total = produitService.count();
        int pages = (int) Math.ceil(total / 3.0);
        for (int page = 1; page <= pages; page++) {
            log("  page " + page + "/" + pages + " : " + produitService.findPage(page, 3));
        }

        log("\n===== 5. Heritage JOINED (User -> Client, Fournisseur) =====");
        userService.getAll().forEach(u -> log("  " + u.getClass().getSimpleName() + " -> " + u));

        log("\n===== 6. N:N avec entite associative et cle composee =====");
        for (Commande c : commandeService.getAll()) {
            Commande complete = commandeService.getAvecLignes(c.getId());
            StringBuilder sb = new StringBuilder("  Commande #" + complete.getId() + " du " + complete.getDateCommande() + " :");
            for (CommandeProduit l : complete.getLignes()) {
                sb.append(" [").append(l.getProduit().getLibelle()).append(" x").append(l.getQuantite()).append("]");
            }
            log(sb.append(" = ").append(complete.getMontant()).append(" DH"));
        }

        log("\n===== 7. Transactions : rollback si prix negatif =====");
        long avant = produitService.count();
        try {
            produitService.creerProduitTransactionnel("Produit invalide", new BigDecimal("-10"), info.getId());
        } catch (IllegalArgumentException e) {
            log("  Transaction annulee : " + e.getMessage());
        }
        log("  Produits avant = " + avant + ", apres = " + produitService.count() + " (rien n'a ete enregistre)");

        log("\n===== 8. Contexte de persistance : LAZY et entite detachee =====");
        Long idStylo = produitService.searchByLibelle("stylo").get(0).getId();
        Produit detache = produitService.getById(idStylo);
        try {
            detache.getCategorie().getNom();
        } catch (LazyInitializationException e) {
            log("  getById() puis getCategorie().getNom() -> LazyInitializationException (EntityManager ferme)");
        }
        log("  Avec JOIN FETCH -> categorie du stylo = " + produitService.getByIdAvecCategorie(idStylo).getCategorie().getNom());

        log("\n===== 9. Rapport de ventes du mois precedent (Criteria : SUM(prix x quantite)) =====");
        List<RapportVentesService.LigneRapport> rapport = new RapportVentesService().rapportMoisPrecedent();
        rapport.forEach(l -> log("  " + l));

        log("\n===== 10. Session Hibernate native (hibernate.cfg.xml + HibernateUtil) =====");
        try (Session session = HibernateUtil.getSessionFactory().openSession()) {
            Long nb = session.createQuery("select count(p) from Produit p", Long.class).getSingleResult();
            log("  HQL via Session native : " + nb + " produits");
        }
        HibernateUtil.shutdown();

        System.out.println();
        System.out.println("################ RESUME DE L'EXECUTION ################");
        System.out.print(RESUME);
        System.exit(0);
    }
}
