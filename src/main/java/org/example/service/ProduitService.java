package org.example.service;

import org.example.dao.GenericDAO;
import org.example.entities.Categorie;
import org.example.entities.Produit;

import javax.persistence.EntityManager;
import javax.persistence.EntityManagerFactory;
import javax.persistence.EntityTransaction;
import javax.persistence.criteria.CriteriaBuilder;
import javax.persistence.criteria.CriteriaQuery;
import javax.persistence.criteria.Predicate;
import javax.persistence.criteria.Root;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

public class ProduitService extends CrudService<Produit, Long> {

    private final EntityManagerFactory emf = GenericDAO.getEntityManagerFactory();

    public ProduitService() {
        super(Produit.class);
    }

    private <R> R lecture(Function<EntityManager, R> requete) {
        EntityManager em = emf.createEntityManager();
        try {
            return requete.apply(em);
        } finally {
            em.close();
        }
    }

    /** Named Query declaree sur l'entite Produit. */
    public List<Produit> findByCategorie(Long catId) {
        return lecture(em -> em.createNamedQuery("Produit.findByCategorie", Produit.class)
                .setParameter("catId", catId)
                .getResultList());
    }

    public List<Produit> searchByLibelle(String term) {
        return lecture(em -> em.createNamedQuery("Produit.searchByLibelle", Produit.class)
                .setParameter("term", term)
                .getResultList());
    }

    /** Criteria API : filtres optionnels (libelle, prix min, prix max). */
    public List<Produit> search(String term, BigDecimal minPrix, BigDecimal maxPrix) {
        return lecture(em -> {
            CriteriaBuilder cb = em.getCriteriaBuilder();
            CriteriaQuery<Produit> cq = cb.createQuery(Produit.class);
            Root<Produit> root = cq.from(Produit.class);
            List<Predicate> predicates = new ArrayList<>();
            if (term != null && !term.isEmpty()) {
                predicates.add(cb.like(cb.lower(root.get("libelle")), "%" + term.toLowerCase() + "%"));
            }
            if (minPrix != null) {
                predicates.add(cb.ge(root.get("prix"), minPrix));
            }
            if (maxPrix != null) {
                predicates.add(cb.le(root.get("prix"), maxPrix));
            }
            cq.where(predicates.toArray(new Predicate[0])).orderBy(cb.asc(root.get("prix")));
            return em.createQuery(cq).getResultList();
        });
    }

    /** Pagination JPQL : setFirstResult / setMaxResults. */
    public List<Produit> findPage(int pageNumber, int pageSize) {
        return lecture(em -> em.createQuery("SELECT p FROM Produit p ORDER BY p.id", Produit.class)
                .setFirstResult((pageNumber - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList());
    }

    /** JOIN FETCH : charge la categorie (LAZY) dans la meme requete -> pas de LazyInitializationException. */
    public Produit getByIdAvecCategorie(Long id) {
        return lecture(em -> em.createQuery(
                        "SELECT p FROM Produit p JOIN FETCH p.categorie WHERE p.id = :id", Produit.class)
                .setParameter("id", id)
                .getSingleResult());
    }

    /**
     * Transaction explicite (etape 11) : le produit est insere PUIS la regle metier est verifiee ;
     * en cas d'erreur, rollback -> rien n'est enregistre.
     */
    public Produit creerProduitTransactionnel(String libelle, BigDecimal prix, Long categorieId) {
        EntityManager em = emf.createEntityManager();
        EntityTransaction tx = em.getTransaction();
        try {
            tx.begin();
            Categorie cat = em.getReference(Categorie.class, categorieId);
            Produit p = new Produit(libelle, prix, cat);
            em.persist(p);                       // INSERT envoye (IDENTITY)
            if (p.getPrix().compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("Prix negatif");
            }
            tx.commit();
            return p;
        } catch (RuntimeException e) {
            if (tx.isActive()) tx.rollback();    // l'INSERT est annule
            throw e;
        } finally {
            em.close();
        }
    }
}
