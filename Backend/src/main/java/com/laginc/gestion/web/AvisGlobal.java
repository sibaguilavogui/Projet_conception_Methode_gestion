package com.laginc.gestion.web;

import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Données présentes sur toutes les pages : l'utilisateur connecté et son compteur d'approbations. */
@ControllerAdvice
public class AvisGlobal {

    private final ServiceFeuilleTemps feuilles;

    public AvisGlobal(ServiceFeuilleTemps feuilles) {
        this.feuilles = feuilles;
    }

    @ModelAttribute("utilisateurConnecte")
    public DetailsUtilisateur utilisateurConnecte(@AuthenticationPrincipal DetailsUtilisateur connecte) {
        return connecte;
    }

    /**
     * US-17 : le badge de la barre latérale. Pas besoin de tester le rôle —
     * le décompte ne retient que les projets dont l'utilisateur est gestionnaire,
     * donc il vaut naturellement 0 pour un employé ou l'administrateur.
     */
    @ModelAttribute("nbApprobations")
    public long nbApprobations(@AuthenticationPrincipal DetailsUtilisateur connecte) {
        if (connecte == null) {
            return 0;
        }
        return feuilles.compterAApprouver(connecte.getId());
    }
}