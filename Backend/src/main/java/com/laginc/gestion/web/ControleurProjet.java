package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireProjet;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceProjet;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Création, modification et consultation des projets (US-01, US-05, US-06). */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurProjet {

    private static final String LISTE = "redirect:/gestionnaire/projets";

    private final ServiceProjet service;

    public ControleurProjet(ServiceProjet service) {
        this.service = service;
    }

    @GetMapping("/projets")
    public String liste(@RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "statut", required = false) String statut,
                        @RequestParam(name = "mesProjets", required = false) Boolean mesProjets,
                        @AuthenticationPrincipal DetailsUtilisateur connecte,
                        Model model) {
        boolean seulementLesMiens = Boolean.TRUE.equals(mesProjets);
        model.addAttribute("projets", service.lister(q, statut, seulementLesMiens, connecte.getId()));
        model.addAttribute("q", q);
        model.addAttribute("statut", statut);
        model.addAttribute("mesProjets", seulementLesMiens);
        return "gestionnaire/projets";
    }

    /** Interrogé par le formulaire pendant la frappe : « true » si le code est libre. */
    @GetMapping(value = "/projets/code-disponible", produces = MediaType.TEXT_PLAIN_VALUE)
    @ResponseBody
    public String codeDisponible(@RequestParam("code") String code,
                                 @RequestParam(name = "id", required = false) Long id) {
        return Boolean.toString(service.codeDisponible(code, id));
    }

    /** Formulaire vide. */
    @GetMapping("/projet-formulaire")
    public String nouveau(Model model) {
        if (!model.containsAttribute("formulaire")) {
            model.addAttribute("formulaire", new FormulaireProjet());
        }
        model.addAttribute("modification", false);
        model.addAttribute("idProjet", null);
        return "gestionnaire/projet-formulaire";
    }

    /** Formulaire pré-rempli avec un projet existant. */
    @GetMapping("/projet-formulaire/{id}")
    public String editer(@PathVariable("id") Long id,
                         @AuthenticationPrincipal DetailsUtilisateur connecte,
                         Model model,
                         RedirectAttributes redirection) {
        try {
            Projet p = service.trouver(id);
            if (!p.estGerePar(connecte.getId())) {
                redirection.addFlashAttribute("messageErreur", "Vous ne pouvez modifier que vos propres projets.");
                return LISTE;
            }
            if (!model.containsAttribute("formulaire")) {
                model.addAttribute("formulaire", versFormulaire(p));
            }
            model.addAttribute("modification", true);
            model.addAttribute("idProjet", id);
            return "gestionnaire/projet-formulaire";
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return LISTE;
        }
    }

    @PostMapping("/projets")
    public String creer(@ModelAttribute("formulaire") FormulaireProjet formulaire,
                        @AuthenticationPrincipal DetailsUtilisateur connecte,
                        RedirectAttributes redirection) {
        try {
            Projet p = service.creer(formulaire, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le projet " + p.getCodeProjet() + " a été créé.");
            return LISTE;
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            redirection.addFlashAttribute("formulaire", formulaire);
            return "redirect:/gestionnaire/projet-formulaire";
        }
    }

    @PostMapping("/projets/{id}")
    public String modifier(@PathVariable("id") Long id,
                           @ModelAttribute("formulaire") FormulaireProjet formulaire,
                           @AuthenticationPrincipal DetailsUtilisateur connecte,
                           RedirectAttributes redirection) {
        try {
            Projet p = service.modifier(id, formulaire, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le projet " + p.getCodeProjet() + " a été mis à jour.");
            return LISTE;
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            redirection.addFlashAttribute("formulaire", formulaire);
            return "redirect:/gestionnaire/projet-formulaire/" + id;
        }
    }

    @PostMapping("/projets/{id}/supprimer")
    public String supprimer(@PathVariable("id") Long id,
                            @AuthenticationPrincipal DetailsUtilisateur connecte,
                            RedirectAttributes redirection) {
        try {
            String code = service.supprimer(id, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "Le projet " + code + " a été supprimé.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return LISTE;
    }

    private FormulaireProjet versFormulaire(Projet p) {
        FormulaireProjet f = new FormulaireProjet();
        f.setCode(p.getCodeProjet());
        f.setTitre(p.getTitre());
        f.setDescription(p.getDescription());
        f.setBudgetHeures(p.getHeuresEstimeesTotales() == null ? "" : p.getHeuresEstimeesTotales().toPlainString());
        f.setDateDebut(p.getDateDebut() == null ? "" : p.getDateDebut().toString());
        f.setDateEcheance(p.getDateEcheance() == null ? "" : p.getDateEcheance().toString());
        f.setStatut(p.getStatutProjet().name());
        return f;
    }
}