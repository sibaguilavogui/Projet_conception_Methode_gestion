package com.laginc.gestion.service;

import com.laginc.gestion.modele.Tache;

/** Une tâche et sa progression, prêtes à afficher. */
public class SuiviTache {

    private final Tache tache;
    private final Progression progression;

    public SuiviTache(Tache tache, Progression progression) {
        this.tache = tache;
        this.progression = progression;
    }

    public Tache getTache() { return tache; }
    public Progression getProgression() { return progression; }
    public int getNiveau() { return tache.getNiveau(); }
}