package org.example;

import org.example.entities.Categorie;
import org.example.entities.Produit;
import org.example.service.CrudService;
import org.example.service.ProduitService;
import org.hibernate.LazyInitializationException;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;

import static org.junit.Assert.*;

/** Test de l'enonce (etape 12) + CRUD generique et cycle de vie. */
public class ProduitDaoTest {

    private static CrudService<Categorie, Long> catService;
    private static ProduitService prodService;

    @BeforeClass
    public static void init() {
        System.setProperty("net.bytebuddy.experimental", "true");
        catService = new CrudService<>(Categorie.class);
        prodService = new ProduitService();
    }

    private static String unique(String nom) {
        return nom + "-" + System.nanoTime();
    }

    @Test
    public void testCreateProduitAvecCategorie() {
        Categorie cat = new Categorie(unique("Papeterie"));
        catService.create(cat);
        Produit p = new Produit("Stylo", new BigDecimal("1.20"), cat);
        prodService.create(p);
        assertNotNull(p.getId());
        // getById() ferme l'EntityManager : la categorie LAZY doit etre chargee par JOIN FETCH
        Produit fetched = prodService.getByIdAvecCategorie(p.getId());
        assertEquals(cat.getNom(), fetched.getCategorie().getNom());
    }

    @Test(expected = LazyInitializationException.class)
    public void testLazyHorsContexteDePersistance() {
        Categorie cat = new Categorie(unique("Lazy"));
        catService.create(cat);
        Produit p = new Produit("Gomme", new BigDecimal("0.80"), cat);
        prodService.create(p);
        Produit detache = prodService.getById(p.getId());
        detache.getCategorie().getNom();   // entite detachee + proxy LAZY non initialise
    }

    @Test
    public void testCrudCompletSurCategorie() {
        Categorie cat = new Categorie(unique("Temp"));
        catService.create(cat);
        long apresCreation = catService.count();

        cat.setNom(unique("Renommee"));
        Categorie maj = catService.update(cat);
        assertEquals(cat.getNom(), catService.getById(maj.getId()).getNom());

        catService.delete(maj);
        assertNull(catService.getById(maj.getId()));
        assertEquals(apresCreation - 1, catService.count());
    }

    @Test(expected = IllegalArgumentException.class)
    public void testServiceRefuseEntiteNulle() {
        catService.create(null);
    }

    @Test
    public void testTransactionAnnuleeSiPrixNegatif() {
        Categorie cat = new Categorie(unique("Tx"));
        catService.create(cat);
        long avant = prodService.count();
        try {
            prodService.creerProduitTransactionnel("Invalide", new BigDecimal("-5"), cat.getId());
            fail("Une exception etait attendue");
        } catch (IllegalArgumentException attendu) {
            // rollback effectue
        }
        assertEquals(avant, prodService.count());
    }
}
