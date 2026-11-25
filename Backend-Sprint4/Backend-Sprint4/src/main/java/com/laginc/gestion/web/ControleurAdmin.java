package com.laginc.gestion.web;

import com.laginc.gestion.modele.StatutCompte;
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

/** Pages de l'administrateur : tableau de bord et gestion des utilisateurs (US-19). */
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
        model.addAttribute("nbTotal", service.nombreTotal());
        model.addAttribute("nbEnAttente", service.nombreParStatut(StatutCompte.EN_ATTENTE));
        model.addAttribute("nbActifs", service.nombreParStatut(StatutCompte.ACTIF));
        model.addAttribute("nbDesactives", service.nombreParStatut(StatutCompte.DESACTIVE));
        model.addAttribute("nbAdmins", service.nombreParRole("ADMIN"));
        model.addAttribute("nbGestionnaires", service.nombreParRole("GESTIONNAIRE"));
        model.addAttribute("nbEmployes", service.nombreParRole("EMPLOYE"));
        return "admin/tableau-bord";
    }

    /** Liste des comptes lue dans la base. */
    @GetMapping("/utilisateurs")
    public String utilisateurs(@RequestParam(name = "q", required = false) String q,
                               @RequestParam(name = "role", required = false) String role,
                               @RequestParam(name = "statut", required = false) String statut,
                               Model model) {
        model.addAttribute("utilisateurs", service.lister(q, role, statut));
        model.addAttribute("enAttente", service.lister(null, null, "EN_ATTENTE"));
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("statut", statut);
        return "admin/utilisateurs";
    }

    /** Création directe par l'administrateur : le compte est actif tout de suite. */
    @PostMapping("/utilisateurs")
    public String creer(@ModelAttribute FormulaireUtilisateur formulaire, RedirectAttributes redirection) {
        try {
            Utilisateur u = service.creer(formulaire);
            redirection.addFlashAttribute("messageSucces",
                    "Le compte de " + u.getNomComplet() + " a été créé et activé. "
                            + "Transmettez-lui le mot de passe que vous venez de choisir.");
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

    /** Approbation d'une demande : l'administrateur attribue le rôle définitif. */
    @PostMapping("/utilisateurs/{id}/activer")
    public String activer(@PathVariable("id") Long id, @RequestParam("role") String role,
                          @AuthenticationPrincipal DetailsUtilisateur connecte, RedirectAttributes redirection) {
        try {
            Utilisateur u = service.activer(id, role, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le compte de " + u.getNomComplet() + " est activé avec le rôle « " + u.getLibelleRole() + " ».");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/admin/utilisateurs";
    }

    /** Désactivation ou remise en attente d'un compte. */
    @PostMapping("/utilisateurs/{id}/statut")
    public String changerStatut(@PathVariable("id") Long id, @RequestParam("statut") StatutCompte statut,
                                @AuthenticationPrincipal DetailsUtilisateur connecte, RedirectAttributes redirection) {
        try {
            service.changerStatut(id, statut, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "Le compte est maintenant « " + statut.getLibelle() + " ».");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return "redirect:/admin/utilisateurs";
    }

    /** Bouton « Courriel » : prévient la personne de l'état de son compte. */
    @PostMapping("/utilisateurs/{id}/courriel")
    public String envoyerCourriel(@PathVariable("id") Long id, RedirectAttributes redirection) {
        try {
            Utilisateur u = service.trouver(id);
            if (u.isActif()) {
                courriel.envoyerCompteActive(u);
            } else {
                courriel.envoyerCompteDesactive(u);
            }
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