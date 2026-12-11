package com.laginc.gestion.modele;

/**
 * Colonnes du tableau Kanban, qui servent aussi de statut de tâche (US-04).
 * La saisie d'heures reste ouverte jusqu'en revue incluse ; elle se ferme
 * quand la tâche passe à FINI (US-08).
 */
public enum StatutTache {

    BACKLOG("Backlog", "statut statut-en-attente"),
    PRET("Prêt", "statut statut-en-attente"),
    EN_COURS("En cours", "statut statut-active"),
    EN_REVUE("En revue", "statut statut-en-revision"),
    FINI("Fini", "statut statut-terminee");

    private final String libelle;
    private final String css;

    StatutTache(String libelle, String css) {
        this.libelle = libelle;
        this.css = css;
    }

    public String getLibelle() { return libelle; }
    public String getCss() { return css; }
}