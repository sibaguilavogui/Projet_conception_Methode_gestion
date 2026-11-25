package com.laginc.gestion.web;

import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * Sert les pages du gestionnaire et de l'employé (sprint 3, point 1).
 * Elles affichent encore les données d'exemple du sprint 2 : les user stories
 * (projets, tâches, feuilles de temps) seront branchées aux prochains sprints.
 * L'accès à chaque dossier est déjà protégé par rôle (voir ConfigSecurite).
 */
@Controller
public class ControleurPages {

    private static final Set<String> PAGES_GESTIONNAIRE = Set.of(
            "tableau-bord", "projets", "projet-detail", "projet-formulaire", "taches", "tache-formulaire",
            "modeles", "approbations", "kanban", "estime-reel");

    private static final Set<String> PAGES_EMPLOYE = Set.of(
            "tableau-bord", "projets", "projet-detail", "mes-taches", "feuille-temps");

    @GetMapping("/gestionnaire/{page}")
    public String gestionnaire(@PathVariable("page") String page) {
        return afficher("gestionnaire", page, PAGES_GESTIONNAIRE);
    }

    @GetMapping("/employe/{page}")
    public String employe(@PathVariable("page") String page) {
        return afficher("employe", page, PAGES_EMPLOYE);
    }

    private String afficher(String dossier, String page, Set<String> pages) {
        if (!pages.contains(page)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return dossier + "/" + page;
    }
}
