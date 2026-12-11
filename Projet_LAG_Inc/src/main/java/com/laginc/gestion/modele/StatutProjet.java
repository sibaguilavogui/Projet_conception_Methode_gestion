package com.laginc.gestion.modele;

/** États d'un projet (cahier des charges, section 2.1). */
public enum StatutProjet {

    ACTIF("Actif", "statut statut-actif"),
    EN_ATTENTE("En attente", "statut statut-en-attente"),
    COMPLETE("Complété", "statut statut-complete");

    private final String libelle;
    private final String css;

    StatutProjet(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() { return libelle; }
    public String getCss() { return css; }
}