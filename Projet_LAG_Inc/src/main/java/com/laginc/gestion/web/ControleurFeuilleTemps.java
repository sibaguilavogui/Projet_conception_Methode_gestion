package com.laginc.gestion.web;

import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireSaisie;
import com.laginc.gestion.service.JourFeuille;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import com.laginc.gestion.service.ServiceTache;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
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

/** Feuille de temps de l'employé : une par semaine, tous projets confondus (US-08, US-09, US-10). */
@Controller
@RequestMapping("/employe")
public class ControleurFeuilleTemps {

    private final ServiceFeuilleTemps service;
    private final ServiceTache taches;

    public ControleurFeuilleTemps(ServiceFeuilleTemps service, ServiceTache taches) {
        this.service = service;
        this.taches = taches;
    }

    @GetMapping("/feuille-temps")
    public String feuille(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @RequestParam(required = false) String jour,
                          Model model) {
        LocalDate reference = (jour == null || jour.isBlank()) ? LocalDate.now() : LocalDate.parse(jour);
        FeuilleTemps feuille = service.feuilleDeLaSemaine(connecte.getId(), reference);
        LocalDate aujourdhui = LocalDate.now();

        // Une entrée par journée : heures tous projets confondus, c'est ce que plafonnent les 16 h
        List<JourFeuille> joursFeuille = new ArrayList<>();
        for (LocalDate j : service.joursDeLaSemaine(feuille)) {
            BigDecimal total = service.heuresDuJour(connecte.getId(), j);
            joursFeuille.add(new JourFeuille(j, total,
                    total.compareTo(FeuilleTemps.MAXIMUM_PAR_JOUR) >= 0,
                    j.equals(aujourdhui)));
        }

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("formulaire", new FormulaireSaisie());
        model.addAttribute("feuille", feuille);
        model.addAttribute("joursFeuille", joursFeuille);
        model.addAttribute("semainePrecedente", feuille.getSemaineDebut().minusWeeks(1));
        model.addAttribute("semaineSuivante", feuille.getSemaineDebut().plusWeeks(1));
        List<Tache> mesTaches = taches.mesTaches(connecte.getId());
        model.addAttribute("mesTaches", mesTaches);
        model.addAttribute("mesProjets", projetsOuverts(mesTaches));
        return "employe/feuille-temps";
    }

    @PostMapping("/feuille-temps/saisies")
    public String ajouter(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @ModelAttribute("formulaire") FormulaireSaisie formulaire,
                          @RequestParam(required = false) String jour,
                          RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.ajouterSaisie(connecte.getId(), formulaire);
            redirection.addFlashAttribute("messageSucces", "Heures enregistrées.");
            return retour(feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(jour);
        }
    }

    @PostMapping("/feuille-temps/saisies/{id}/modifier")
    public String modifier(@AuthenticationPrincipal DetailsUtilisateur connecte,
                           @PathVariable Long id,
                           @RequestParam(required = false) String heures,
                           @RequestParam(required = false) String commentaire,
                           @RequestParam(required = false) String jour,
                           RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.modifierSaisie(connecte.getId(), id, heures, commentaire);
            redirection.addFlashAttribute("messageSucces", "Ligne corrigée.");
            return retour(feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(jour);
        }
    }

    @PostMapping("/feuille-temps/saisies/{id}/supprimer")
    public String supprimer(@AuthenticationPrincipal DetailsUtilisateur connecte,
                            @PathVariable Long id,
                            @RequestParam(required = false) String jour,
                            RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.supprimerSaisie(connecte.getId(), id);
            redirection.addFlashAttribute("messageSucces", "Ligne supprimée.");
            return retour(feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(jour);
        }
    }

    @PostMapping("/feuille-temps/{id}/soumettre")
    public String soumettre(@AuthenticationPrincipal DetailsUtilisateur connecte,
                            @PathVariable Long id,
                            RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.soumettre(connecte.getId(), id);
            redirection.addFlashAttribute("messageSucces",
                    "Feuille soumise. Chaque projet part à son gestionnaire.");
            return retour(feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(null);
        }
    }

    /** Les projets de la liste déroulante, un seul par code, pour grouper les tâches. */
    private List<Projet> projetsOuverts(List<Tache> mesTaches) {
        List<Projet> projets = new ArrayList<>();
        for (Tache t : mesTaches) {
            if (t.isTerminee()) {
                continue;
            }
            Long id = t.getProjet().getIdProjet();
            if (projets.stream().noneMatch(p -> p.getIdProjet().equals(id))) {
                projets.add(t.getProjet());
            }
        }
        projets.sort(Comparator.comparing(Projet::getCodeProjet));
        return projets;
    }

    private String retour(String jour) {
        return (jour == null || jour.isBlank())
                ? "redirect:/employe/feuille-temps"
                : "redirect:/employe/feuille-temps?jour=" + jour;
    }
}