package com.laginc.gestion.web;

import com.laginc.gestion.modele.Affectation;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireTache;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceTache;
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

/** Création, modification et affectation des tâches (US-02, US-03, US-04). */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurTache {

    private static final String LISTE = "redirect:/gestionnaire/taches";

    private final ServiceTache service;
    private final ServiceProjet projets;

    public ControleurTache(ServiceTache service, ServiceProjet projets) {
        this.service = service;
        this.projets = projets;
    }

    @GetMapping("/taches")
    public String liste(@RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "projet", required = false) Long idProjet,
                        @RequestParam(name = "statut", required = false) String statut,
                        @AuthenticationPrincipal DetailsUtilisateur connecte,
                        Model model) {
        model.addAttribute("taches", service.lister(connecte.getId(), q, idProjet, statut));
        model.addAttribute("mesProjets", projets.mesProjets(connecte.getId()));
        model.addAttribute("q", q);
        model.addAttribute("projetChoisi", idProjet);
        model.addAttribute("statut", statut);
        return "gestionnaire/taches";
    }

    @GetMapping("/tache-formulaire")
    public String nouvelle(@RequestParam(name = "projet", required = false) Long idProjet,
                           @RequestParam(name = "parent", required = false) Long idParente,
                           @AuthenticationPrincipal DetailsUtilisateur connecte,
                           Model model) {
        if (!model.containsAttribute("formulaire")) {
            FormulaireTache f = new FormulaireTache();
            f.setStatut("BACKLOG");
            f.setHeuresEstimees("0");
            if (idProjet != null) {
                f.setIdProjet(String.valueOf(idProjet));
            }
            if (idParente != null) {
                f.setIdParente(String.valueOf(idParente));
            }
            model.addAttribute("formulaire", f);
        }
        preparerListes(model, connecte);
        model.addAttribute("modification", false);
        model.addAttribute("idTache", null);
        return "gestionnaire/tache-formulaire";
    }

    @GetMapping("/tache-formulaire/{id}")
    public String editer(@PathVariable("id") Long id,
                         @AuthenticationPrincipal DetailsUtilisateur connecte,
                         Model model,
                         RedirectAttributes redirection) {
        try {
            Tache t = service.trouver(id);
            if (!t.getProjet().estGerePar(connecte.getId())) {
                redirection.addFlashAttribute("messageErreur",
                        "Vous ne pouvez modifier que les tâches de vos propres projets.");
                return LISTE;
            }
            if (!model.containsAttribute("formulaire")) {
                model.addAttribute("formulaire", versFormulaire(t));
            }
            preparerListes(model, connecte);
            model.addAttribute("modification", true);
            model.addAttribute("idTache", id);
            return "gestionnaire/tache-formulaire";
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return LISTE;
        }
    }

    @PostMapping("/taches")
    public String creer(@ModelAttribute("formulaire") FormulaireTache formulaire,
                        @AuthenticationPrincipal DetailsUtilisateur connecte,
                        RedirectAttributes redirection) {
        try {
            Tache t = service.creer(formulaire, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "La tâche « " + t.getNomTache() + " » a été créée.");
            return LISTE;
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            redirection.addFlashAttribute("formulaire", formulaire);
            return "redirect:/gestionnaire/tache-formulaire";
        }
    }

    @PostMapping("/taches/{id}")
    public String modifier(@PathVariable("id") Long id,
                           @ModelAttribute("formulaire") FormulaireTache formulaire,
                           @AuthenticationPrincipal DetailsUtilisateur connecte,
                           RedirectAttributes redirection) {
        try {
            Tache t = service.modifier(id, formulaire, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "La tâche « " + t.getNomTache() + " » a été mise à jour.");
            return LISTE;
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            redirection.addFlashAttribute("formulaire", formulaire);
            return "redirect:/gestionnaire/tache-formulaire/" + id;
        }
    }

    /** Supprime la tâche et toute sa descendance. */
    @PostMapping("/taches/{id}/supprimer")
    public String supprimer(@PathVariable("id") Long id,
                            @AuthenticationPrincipal DetailsUtilisateur connecte,
                            RedirectAttributes redirection) {
        try {
            String nom = service.trouver(id).getNomTache();
            int sousTaches = service.supprimer(id, connecte.getId());
            redirection.addFlashAttribute("messageSucces", sousTaches == 0
                    ? "La tâche « " + nom + " » a été supprimée."
                    : "La tâche « " + nom + " » et ses " + sousTaches + " sous-tâche(s) ont été supprimées.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return LISTE;
    }

    /** Listes déroulantes : projets du gestionnaire, tâches parentes possibles, employés. */
    /** Listes déroulantes : projets du gestionnaire, tâches parentes possibles, employés. */
    private void preparerListes(Model model, DetailsUtilisateur connecte) {
        model.addAttribute("mesProjets", projets.mesProjets(connecte.getId()));
        model.addAttribute("employes", service.employesAssignables());
        // Toutes les tâches de ses projets : le script de la page ne garde
        // que celles qui appartiennent au projet choisi.
        model.addAttribute("tachesParentes", service.lister(connecte.getId(), null, null, null));
    }

    private FormulaireTache versFormulaire(Tache t) {
        FormulaireTache f = new FormulaireTache();
        f.setIdProjet(String.valueOf(t.getProjet().getIdProjet()));
        f.setIdParente(t.getTacheParente() == null ? "" : String.valueOf(t.getTacheParente().getIdTache()));
        f.setNom(t.getNomTache());
        f.setDescription(t.getDescription());
        f.setHeuresEstimees(t.getHeuresEstimees() == null ? "0" : t.getHeuresEstimees().toPlainString());
        f.setStatut(t.getStatutTache().name());
        f.setEmployes(t.getAffectations().stream()
                .map(Affectation::getEmploye)
                .map(u -> u.getIdUtilisateur())
                .toList());
        return f;
    }
}