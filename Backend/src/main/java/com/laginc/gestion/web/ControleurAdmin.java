package com.laginc.gestion.web;

import com.laginc.gestion.modele.Utilisateur;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireUtilisateur;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceCourriel;
import com.laginc.gestion.service.ServiceUtilisateur;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Pages de l'administrateur : tableau de bord et gestion des utilisateurs (sprint 3, points 2, 3 et 4). */
@Controller
@RequestMapping("/admin")
public class ControleurAdmin {

    private final ServiceUtilisateur service;
    private final ServiceCourriel courriel;

    public ControleurAdmin(ServiceUtilisateur service, ServiceCourriel courriel) {
        this.service = service;
        this.courriel = courriel;
    }

    @GetMapping("/tableau-bord")
    public String tableauBord(Model model) {
        long total = service.nombreTotal();
        long actifs = service.nombreActifs();
        model.addAttribute("nbTotal", total);
        model.addAttribute("nbActifs", actifs);
        model.addAttribute("nbDesactives", total - actifs);
        model.addAttribute("nbAdmins", service.nombreParRole("ADMIN"));
        model.addAttribute("nbGestionnaires", service.nombreParRole("GESTIONNAIRE"));
        model.addAttribute("nbEmployes", service.nombreParRole("EMPLOYE"));
        return "admin/tableau-bord";
    }

    /** Liste des utilisateurs lue dans la base (point 3). */
    @GetMapping("/utilisateurs")
    public String utilisateurs(@RequestParam(name = "q", required = false) String q,
                               @RequestParam(name = "role", required = false) String role,
                               Model model) {
        model.addAttribute("utilisateurs", service.lister(q, role));
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        return "admin/utilisateurs";
    }

    /** Création d'un compte, validée par le serveur et la base (point 2). */
    @PostMapping("/utilisateurs")
    public String creer(@ModelAttribute FormulaireUtilisateur formulaire, RedirectAttributes redirection) {
        try {
            Utilisateur u = service.creer(formulaire);
            redirection.addFlashAttribute("messageSucces", "Le compte de " + u.getNomComplet() + " a été créé.");
        } catch (RegleException e) {
            renvoyerFormulaire(redirection, e, formulaire, "/admin/utilisateurs", "creer");
        }
        return "redirect:/admin/utilisateurs";
    }

    @PostMapping("/utilisateurs/{id}")
    public String modifier(@PathVariable("id") Long id, @ModelAttribute FormulaireUtilisateur formulaire,
                           @AuthenticationPrincipal DetailsUtilisateur connecte, RedirectAttributes redirection) {
        try {
            service.modifier(id, formulaire, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "Les modifications ont été enregistrées.");
        } catch (RegleException e) {
            renvoyerFormulaire(redirection, e, formulaire, "/admin/utilisateurs/" + id, "modifier");
        }
        return "redirect:/admin/utilisateurs";
    }

    @PostMapping("/utilisateurs/{id}/actif")
    public String changerActif(@PathVariable("id") Long id, @RequestParam("actif") boolean actif,
                               @AuthenticationPrincipal DetailsUtilisateur connecte, RedirectAttributes redirection) {
        try {
            service.changerActif(id, actif, connecte.getId());
            redirection.addFlashAttribute("messageSucces", actif ? "Le compte a été réactivé." : "Le compte a été désactivé.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/admin/utilisateurs";
    }

    /** Bouton « Courriel » : envoie ses informations de compte à l'utilisateur (point 4). */
    @PostMapping("/utilisateurs/{id}/courriel")
    public String envoyerCourriel(@PathVariable("id") Long id, RedirectAttributes redirection) {
        try {
            Utilisateur u = service.trouver(id);
            courriel.envoyerInformationsCompte(u);
            redirection.addFlashAttribute("messageSucces", "Courriel envoyé à " + u.getCourriel() + ".");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/admin/utilisateurs";
    }

    /** En cas d'erreur, la fenêtre se rouvre avec ce qui avait été saisi (sauf le mot de passe). */
    private void renvoyerFormulaire(RedirectAttributes redirection, RegleException e,
                                    FormulaireUtilisateur f, String action, String mode) {
        f.setMotDePasse(null);
        redirection.addFlashAttribute("messageErreur", e.getMessage());
        redirection.addFlashAttribute("formulaireRefuse", f);
        redirection.addFlashAttribute("actionRefusee", action);
        redirection.addFlashAttribute("modeRefuse", mode);
    }
}
