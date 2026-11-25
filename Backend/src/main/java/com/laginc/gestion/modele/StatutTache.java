package com.laginc.gestion.modele;

/**
 * États d'une tâche (US-04).
 * Une tâche TERMINEE n'accepte plus de saisie d'heures (US-08).
 */
public enum StatutTache {

    ACTIVE("Active", "statut statut-active"),
    EN_ATTENTE("En attente", "statut statut-en-attente"),
    EN_REVISION("En révision", "statut statut-en-revision"),
    TERMINEE("Terminée", "statut statut-terminee");

    private final String libelle;
    private final String css;

    StatutTache(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() { return libelle; }
    public String getCss() { return css; }
}