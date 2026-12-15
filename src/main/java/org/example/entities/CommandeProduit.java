package org.example.entities;

import javax.persistence.*;

/** Entite associative N:N Commande <-> Produit, avec un attribut propre : la quantite. */
@Entity
@Table(name = "commande_produit")
public class CommandeProduit {

    @EmbeddedId
    private CommandeProduitPK id;

    /** @MapsId : commande_id de la cle composee = id de la commande. */
    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("commandeId")
    private Commande commande;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("produitId")
    private Produit produit;

    @Column(nullable = false)
    private int quantite;

    public CommandeProduit() {}

    public CommandeProduit(Commande commande, Produit produit, int quantite) {
        this.commande = commande;
        this.produit = produit;
        this.quantite = quantite;
        // Les valeurs sont recopiees depuis les associations par @MapsId au moment du persist
        this.id = new CommandeProduitPK(commande.getId(), produit.getId());
    }

    public CommandeProduitPK getId() { return id; }
    public Commande getCommande() { return commande; }
    public Produit getProduit() { return produit; }
    public void setProduit(Produit produit) { this.produit = produit; }
    public int getQuantite() { return quantite; }
    public void setQuantite(int quantite) { this.quantite = quantite; }
}
