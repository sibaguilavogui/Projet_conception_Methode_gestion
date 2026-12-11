package com.laginc.gestion.modele;

/** Cycle de vie d'une feuille de temps (US-17). */
public enum StatutFeuille {

    BROUILLON("Brouillon", "statut statut-en-attente"),
    SOUMISE("En attente d'approbation", "statut statut-en-attente"),
    APPROUVEE("Approuvée", "statut statut-actif"),
    REJETEE("Rejetée", "statut statut-rejetee");

    private final String libelle;
    private final String css;

    StatutFeuille(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() {
        return libelle;
    }

    public String getCss() {
        return css;
    }
}