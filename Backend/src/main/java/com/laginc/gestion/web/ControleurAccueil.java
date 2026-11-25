package com.laginc.gestion.web;

import com.laginc.gestion.securite.DetailsUtilisateur;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Connexion, page d'accueil selon le rôle et accès refusé. */
@Controller
public class ControleurAccueil {

    @GetMapping("/")
    public String racine(@AuthenticationPrincipal DetailsUtilisateur connecte) {
        return connecte == null ? "redirect:/connexion" : "redirect:" + connecte.getPageAccueil();
    }

    @GetMapping("/connexion")
    public String connexion(@AuthenticationPrincipal DetailsUtilisateur connecte) {
        // déjà connecté : on l'envoie directement sur sa page d'accueil
        return connecte == null ? "connexion" : "redirect:" + connecte.getPageAccueil();
    }

    @GetMapping("/acces-refuse")
    public String accesRefuse() {
        return "acces-refuse";
    }
}
