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
     * Les classes de colonne d'app.css datent du prototype à quatre colonnes.
     * On les réutilise plutôt que de toucher à une feuille de style partagée :
     * Backlog et Prêt se partagent la même teinte.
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