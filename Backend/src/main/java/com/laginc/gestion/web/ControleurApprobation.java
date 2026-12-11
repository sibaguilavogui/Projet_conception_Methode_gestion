package com.laginc.gestion.web;

import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * US-17 : le gestionnaire tranche projet par projet.
 * Une feuille couvrant trois projets apparaît ici sous trois entrées distinctes,
 * et ce gestionnaire ne voit que celles qui relèvent de lui.
 */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurApprobation {

    private final ServiceFeuilleTemps service;

    public ControleurApprobation(ServiceFeuilleTemps service) {
        this.service = service;
    }

    @GetMapping("/approbations")
    public String liste(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("approbations", service.aApprouver(connecte.getId()));
        return "gestionnaire/approbations";
    }

    @PostMapping("/approbations/{id}/approuver")
    public String approuver(@AuthenticationPrincipal DetailsUtilisateur connecte,
                            @PathVariable Long id,
                            RedirectAttributes redirection) {
        try {
            service.approuver(id, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "Heures approuvées pour ce projet.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/gestionnaire/approbations";
    }

    @PostMapping("/approbations/{id}/rejeter")
    public String rejeter(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @PathVariable Long id,
                          @RequestParam(required = false) String motif,
                          RedirectAttributes redirection) {
        try {
            service.rejeter(id, connecte.getId(), motif);
            redirection.addFlashAttribute("messageSucces", "Rejeté. L'employé peut corriger sa feuille.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/gestionnaire/approbations";
    }
}