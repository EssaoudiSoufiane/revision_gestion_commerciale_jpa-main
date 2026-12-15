package org.example.service;

import org.example.dao.GenericDAO;
import org.example.entities.Commande;
import org.example.entities.CommandeProduit;
import org.example.entities.Produit;

import javax.persistence.EntityManager;
import javax.persistence.EntityTransaction;

public class CommandeService extends CrudService<Commande, Long> {

    public CommandeService() {
        super(Commande.class);
    }

    @Override
    public void create(Commande commande) {
        if (commande == null || commande.getLignes().isEmpty()) {
            throw new IllegalArgumentException("Une commande doit contenir au moins un produit");
        }
        if (commande.getLignes().stream().anyMatch(l -> l.getQuantite() <= 0)) {
            throw new IllegalArgumentException("La quantite doit etre positive");
        }
        EntityManager em = GenericDAO.getEntityManagerFactory().createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            // Les produits viennent d'un autre EntityManager (deja ferme) : ils sont DETACHES.
            // Avec @MapsId, Hibernate refuse une entite detachee -> on recupere une reference
            // MANAGEE dans le contexte de persistance courant.
            for (CommandeProduit ligne : commande.getLignes()) {
                ligne.setProduit(em.getReference(Produit.class, ligne.getProduit().getId()));
            }
            em.persist(commande);   // cascade ALL -> insere aussi les lignes commande_produit
            tx.commit();
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();
            throw e;
        } finally {
            em.close();
        }
    }

    /** Charge la commande avec ses lignes ET les produits (JOIN FETCH). */
    public Commande getAvecLignes(Long id) {
        EntityManager em = GenericDAO.getEntityManagerFactory().createEntityManager();
        try {
            return em.createQuery("SELECT DISTINCT c FROM Commande c " +
                            "JOIN FETCH c.lignes l JOIN FETCH l.produit WHERE c.id = :id", Commande.class)
                    .setParameter("id", id)
                    .getSingleResult();
        } finally {
            em.close();
        }
    }
}
