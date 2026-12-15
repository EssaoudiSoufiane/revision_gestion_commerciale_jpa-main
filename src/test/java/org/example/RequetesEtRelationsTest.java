package org.example;

import org.example.entities.*;
import org.example.service.CommandeService;
import org.example.service.CrudService;
import org.example.service.ProduitService;
import org.example.service.RapportVentesService;
import org.junit.BeforeClass;
import org.junit.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.Assert.*;

/** Named Queries, Criteria, pagination, heritage JOINED, cle composee et rapport de ventes. */
public class RequetesEtRelationsTest {

    private static final String SUFFIXE = "-" + System.nanoTime();
    private static final YearMonth MOIS_TEST = YearMonth.of(2020, 1);   // isole des autres donnees

    private static CrudService<Categorie, Long> catService;
    private static ProduitService prodService;
    private static CommandeService commandeService;
    private static Categorie bureau, audio;
    private static Produit agrafeuse, classeur, enceinte;

    @BeforeClass
    public static void init() {
        System.setProperty("net.bytebuddy.experimental", "true");
        catService = new CrudService<>(Categorie.class);
        prodService = new ProduitService();
        commandeService = new CommandeService();

        bureau = new Categorie("Bureau" + SUFFIXE);
        audio = new Categorie("Audio" + SUFFIXE);
        catService.create(bureau);
        catService.create(audio);
        agrafeuse = new Produit("Agrafeuse" + SUFFIXE, new BigDecimal("25.00"), bureau);
        classeur = new Produit("Classeur" + SUFFIXE, new BigDecimal("8.50"), bureau);
        enceinte = new Produit("Enceinte" + SUFFIXE, new BigDecimal("300.00"), audio);
        prodService.create(agrafeuse);
        prodService.create(classeur);
        prodService.create(enceinte);

        Commande c1 = new Commande(MOIS_TEST.atDay(5));
        c1.addProduit(agrafeuse, 2);    //  50.00 Bureau
        c1.addProduit(enceinte, 1);     // 300.00 Audio
        commandeService.create(c1);
        Commande c2 = new Commande(MOIS_TEST.atDay(20));
        c2.addProduit(classeur, 10);    //  85.00 Bureau
        commandeService.create(c2);
        Commande horsMois = new Commande(MOIS_TEST.plusMonths(1).atDay(1));
        horsMois.addProduit(enceinte, 5);   // ignoree par le rapport de janvier
        commandeService.create(horsMois);
    }

    private static List<String> libelles(List<Produit> produits) {
        return produits.stream().map(Produit::getLibelle).collect(Collectors.toList());
    }

    @Test
    public void namedQueryFindByCategorie() {
        assertEquals(List.of("Agrafeuse" + SUFFIXE, "Classeur" + SUFFIXE),
                libelles(prodService.findByCategorie(bureau.getId())));
    }

    @Test
    public void namedQuerySearchByLibelleInsensibleALaCasse() {
        assertEquals(List.of("Enceinte" + SUFFIXE), libelles(prodService.searchByLibelle("ENCEINTE" + SUFFIXE)));
    }

    @Test
    public void criteriaAvecFiltresOptionnels() {
        List<Produit> res = prodService.search(SUFFIXE, new BigDecimal("10"), new BigDecimal("100"));
        assertEquals(List.of("Agrafeuse" + SUFFIXE), libelles(res));
        assertEquals(3, prodService.search(SUFFIXE, null, null).size());
    }

    @Test
    public void paginationLimiteLeNombreDeResultats() {
        long total = prodService.count();
        assertTrue(total >= 3);
        assertEquals(2, prodService.findPage(1, 2).size());
        int derniere = (int) Math.ceil(total / 2.0);
        int attendu = (int) (total - (derniere - 1) * 2L);
        assertEquals(attendu, prodService.findPage(derniere, 2).size());
    }

    @Test
    public void heritageJoinedRequetePolymorphe() {
        CrudService<User, Long> userService = new CrudService<>(User.class);
        Client client = new Client("Client" + SUFFIXE, LocalDate.of(2024, 1, 1));
        Fournisseur fournisseur = new Fournisseur("Fournisseur" + SUFFIXE, "Rabat");
        userService.create(client);
        userService.create(fournisseur);
        User lu = userService.getById(client.getId());
        assertTrue("le type reel est retrouve", lu instanceof Client);
        assertTrue(userService.getById(fournisseur.getId()) instanceof Fournisseur);
    }

    @Test
    public void commandeAvecCleComposee() {
        Commande cmd = new Commande(LocalDate.now());
        cmd.addProduit(agrafeuse, 3);
        cmd.addProduit(classeur, 4);
        commandeService.create(cmd);
        Commande lue = commandeService.getAvecLignes(cmd.getId());
        assertEquals(2, lue.getLignes().size());
        CommandeProduitPK pk = lue.getLignes().get(0).getId();
        assertEquals(cmd.getId(), pk.getCommandeId());
        assertNotNull(pk.getProduitId());
        assertEquals(new BigDecimal("109.00"), lue.getMontant());
    }

    @Test
    public void cleComposeeInterditLeMemeProduitDeuxFois() {
        Commande cmd = new Commande(LocalDate.now());
        cmd.addProduit(agrafeuse, 1);
        cmd.addProduit(agrafeuse, 2);   // meme couple (commande, produit)
        long avant = commandeService.count();
        try {
            commandeService.create(cmd);
            fail("Le doublon (commande, produit) aurait du etre refuse");
        } catch (RuntimeException attendu) {
            // EntityExistsException / NonUniqueObjectException -> rollback
        }
        assertEquals(avant, commandeService.count());
    }

    @Test(expected = IllegalArgumentException.class)
    public void commandeVideRefusee() {
        commandeService.create(new Commande(LocalDate.now()));
    }

    @Test
    public void rapportDeVentesParCategorie() {
        List<RapportVentesService.LigneRapport> rapport =
                new RapportVentesService().chiffreAffairesParCategorie(MOIS_TEST);
        assertEquals(2, rapport.size());
        assertEquals("Audio" + SUFFIXE, rapport.get(0).getCategorie());
        assertEquals(new BigDecimal("300.00"), rapport.get(0).getChiffreAffaires());
        assertEquals("Bureau" + SUFFIXE, rapport.get(1).getCategorie());
        assertEquals(new BigDecimal("135.00"), rapport.get(1).getChiffreAffaires());
    }
}
