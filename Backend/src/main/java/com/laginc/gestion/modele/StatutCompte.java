package com.laginc.gestion.modele;

/**
 * État d'un compte.
 *
 * EN_ATTENTE : l'utilisateur s'est inscrit, l'administrateur n'a pas encore approuvé.
 * ACTIF      : approuvé, la connexion est permise.
 * DESACTIVE  : accès retiré (départ, refus). L'historique est conservé.
 */
public enum StatutCompte {

    EN_ATTENTE("En attente", "statut statut-en-attente"),
    ACTIF("Actif", "statut statut-actif"),
    DESACTIVE("Désactivé", "statut statut-rejetee");

    private final String libelle;
    private final String css;

    StatutCompte(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() { return libelle; }
    public String getCss() { return css; }
}