package com.laginc.gestion.web;

import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Ajoute l'utilisateur connecté à toutes les pages (barre du haut : nom, initiales, rôle). */
@ControllerAdvice
public class AvisGlobal {

    @ModelAttribute("utilisateurConnecte")
    public DetailsUtilisateur utilisateurConnecte(@AuthenticationPrincipal DetailsUtilisateur connecte) {
        return connecte;
    }

    /** Les statuts de tâche, dans l'ordre du Kanban, pour les listes déroulantes. */
    @ModelAttribute("statutsTache")
    public StatutTache[] statutsTache() {
        return StatutTache.values();
    }
}
