package com.laginc.gestion.service;

import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import java.util.List;

/** Une colonne du tableau Kanban et les tâches qu'elle contient (US-04). */
public class ColonneKanban {

    private final StatutTache statut;
    private final List<Tache> taches;

    public ColonneKanban(StatutTache statut, List<Tache> taches) {
        this.statut = statut;
        this.taches = taches;
    }

    public StatutTache getStatut() { return statut; }
    public List<Tache> getTaches() { return taches; }
    public String getCode() { return statut.name(); }
    public String getLibelle() { return statut.getLibelle(); }
    public int getNombre() { return taches.size(); }

    /**
     * Les noms de classe ne reprennent pas ceux des statuts : les cinq colonnes
     * se partagent quatre teintes, Backlog et Prêt ayant la même.
     */
    public String getCssColonne() {
        switch (statut) {
            case EN_COURS: return "col-active";
            case EN_REVUE: return "col-revision";
            case FINI:     return "col-terminee";
            default:       return "col-attente";
        }
    }
}