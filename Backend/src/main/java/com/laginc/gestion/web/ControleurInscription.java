package com.laginc.gestion.web;

import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireInscription;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceUtilisateur;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Inscription libre.
 * La personne crée son compte et choisit son mot de passe ; le compte reste
 * en attente jusqu'à ce qu'un administrateur l'approuve et fixe son rôle.
 */
@Controller
public class ControleurInscription {

    private final ServiceUtilisateur service;

    public ControleurInscription(ServiceUtilisateur service) {
        this.service = service;
    }

    @GetMapping("/inscription")
    public String formulaire(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        if (connecte != null) {
            return "redirect:" + connecte.getPageAccueil();
        }
        if (!model.containsAttribute("formulaire")) {
            model.addAttribute("formulaire", new FormulaireInscription());
        }
        return "inscription";
    }

    @PostMapping("/inscription")
    public String inscrire(@ModelAttribute("formulaire") FormulaireInscription formulaire,
                           RedirectAttributes redirection) {
        try {
            service.inscrire(formulaire);
            return "redirect:/connexion?inscription";
        } catch (RegleException e) {
            formulaire.setMotDePasse(null);
            formulaire.setConfirmation(null);
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            redirection.addFlashAttribute("formulaire", formulaire);
            return "redirect:/inscription";
        }
    }
}