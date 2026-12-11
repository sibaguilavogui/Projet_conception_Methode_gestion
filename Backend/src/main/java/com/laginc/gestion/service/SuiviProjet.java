package com.laginc.gestion.service;

import com.laginc.gestion.modele.Projet;
import java.util.List;

/** Un projet, sa progression, et celle de chacune de ses tâches. */
public class SuiviProjet {

    private final Projet projet;
    private final Progression progression;
    private final List<SuiviTache> taches;

    public SuiviProjet(Projet projet, Progression progression, List<SuiviTache> taches) {
        this.projet = projet;
        this.progression = progression;
        this.taches = taches;
    }

    public Projet getProjet() { return projet; }
    public Progression getProgression() { return progression; }
    public List<SuiviTache> getTaches() { return taches; }
}