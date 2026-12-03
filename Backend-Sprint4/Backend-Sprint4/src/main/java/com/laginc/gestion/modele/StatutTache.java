package com.laginc.gestion.modele;

/**
 * États d'une tâche (US-04), dans l'ordre des colonnes du tableau Kanban (US-13) :
 * Backlog → Ready → In progress → In review → Done.
 * Une tâche TERMINEE n'accepte plus de saisie d'heures (US-08).
 */
public enum StatutTache {

    BACKLOG("Backlog", "Backlog", "statut statut-backlog"),
    PRETE("Prête", "Ready", "statut statut-prete"),
    EN_COURS("En cours", "In progress", "statut statut-en-cours"),
    EN_REVISION("En révision", "In review", "statut statut-en-revision"),
    TERMINEE("Terminée", "Done", "statut statut-terminee");

    private final String libelle;
    private final String colonne;
    private final String css;

    StatutTache(String libelle, String colonne, String css) {
        this.libelle = libelle;
        this.colonne = colonne;
        this.css = css;
    }

    /** Libellé en français, pour les listes et les formulaires. */
    public String getLibelle() { return libelle; }

    /** Titre de la colonne du tableau Kanban. */
    public String getColonne() { return colonne; }

    public String getCss() { return css; }
}
