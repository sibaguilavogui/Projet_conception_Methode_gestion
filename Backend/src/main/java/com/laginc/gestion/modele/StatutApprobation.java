package com.laginc.gestion.modele;

/** Décision d'un gestionnaire sur la part de feuille qui concerne son projet (US-17). */
public enum StatutApprobation {

    SOUMISE("En attente", "statut statut-en-attente"),
    APPROUVEE("Approuvée", "statut statut-actif"),
    REJETEE("Rejetée", "statut statut-rejetee");

    private final String libelle;
    private final String css;

    StatutApprobation(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() { return libelle; }
    public String getCss() { return css; }
}