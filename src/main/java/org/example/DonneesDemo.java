package org.example;

import org.example.entities.*;
import org.example.service.CommandeService;
import org.example.service.CrudService;
import org.example.service.ProduitService;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Jeu de donnees commun a App et au serveur de rapport. */
public final class DonneesDemo {

    private DonneesDemo() {}

    public static void charger() {
        CrudService<Categorie, Long> catService = new CrudService<>(Categorie.class);
        ProduitService produitService = new ProduitService();
        CommandeService commandeService = new CommandeService();
        CrudService<User, Long> userService = new CrudService<>(User.class);

        Categorie electronique = new Categorie("Electronique");
        Categorie informatique = new Categorie("Informatique");
        Categorie papeterie = new Categorie("Papeterie");
        catService.create(electronique);
        catService.create(informatique);
        catService.create(papeterie);

        Produit smartphone = new Produit("Smartphone", new BigDecimal("2999.00"), electronique);
        Produit casque = new Produit("Casque audio", new BigDecimal("449.90"), electronique);
        Produit clavier = new Produit("Clavier mecanique", new BigDecimal("549.00"), informatique);
        Produit souris = new Produit("Souris sans fil", new BigDecimal("129.50"), informatique);
        Produit ecran = new Produit("Ecran 27 pouces", new BigDecimal("1899.00"), informatique);
        Produit cle = new Produit("Cle USB 64 Go", new BigDecimal("89.00"), informatique);
        Produit stylo = new Produit("Stylo", new BigDecimal("1.20"), papeterie);
        Produit cahier = new Produit("Cahier A4", new BigDecimal("15.00"), papeterie);
        for (Produit p : new Produit[]{smartphone, casque, clavier, souris, ecran, cle, stylo, cahier}) {
            produitService.create(p);
        }

        userService.create(new Client("Sara Benali", LocalDate.of(2025, 9, 15)));
        userService.create(new Client("Youssef Amrani", LocalDate.of(2026, 2, 3)));
        userService.create(new Fournisseur("TechDistrib", "Casablanca, Bd Zerktouni"));

        // Commandes du mois precedent (prises en compte par le rapport)
        LocalDate moisPrecedent = LocalDate.now().minusMonths(1).withDayOfMonth(10);
        Commande c1 = new Commande(moisPrecedent);
        c1.addProduit(clavier, 3);
        c1.addProduit(souris, 5);
        commandeService.create(c1);

        Commande c2 = new Commande(moisPrecedent.plusDays(5));
        c2.addProduit(smartphone, 1);
        c2.addProduit(stylo, 100);
        c2.addProduit(clavier, 1);
        commandeService.create(c2);

        // Commande du mois courant (exclue du rapport du mois precedent)
        Commande c3 = new Commande(LocalDate.now());
        c3.addProduit(ecran, 2);
        commandeService.create(c3);
    }
}
