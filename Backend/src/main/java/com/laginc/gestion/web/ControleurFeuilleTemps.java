package com.laginc.gestion.web;

import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireSaisie;
import com.laginc.gestion.service.JourFeuille;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.ServiceTache;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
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

/** Feuille de temps de l'employé : saisie, consultation, soumission (US-08, US-09, US-10). */
@Controller
@RequestMapping("/employe")
public class ControleurFeuilleTemps {

    private final ServiceFeuilleTemps service;
    private final ServiceTache taches;
    private final ServiceSuivi suivi;

    public ControleurFeuilleTemps(ServiceFeuilleTemps service, ServiceTache taches, ServiceSuivi suivi) {
        this.service = service;
        this.taches = taches;
        this.suivi = suivi;
    }

    @GetMapping("/feuille-temps")
    public String feuille(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @RequestParam(required = false) Long projet,
                          @RequestParam(required = false) String jour,
                          Model model) {
        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("formulaire", new FormulaireSaisie());

        List<Projet> mesProjets = suivi.projetsDeLEmploye(connecte.getId());
        model.addAttribute("mesProjets", mesProjets);
        if (mesProjets.isEmpty()) {
            return "employe/feuille-temps";
        }

        Long idProjet = projet != null ? projet : mesProjets.get(0).getIdProjet();
        LocalDate reference = (jour == null || jour.isBlank()) ? LocalDate.now() : LocalDate.parse(jour);
        preparer(model, connecte, idProjet, reference);
        return "employe/feuille-temps";
    }

    @PostMapping("/feuille-temps/saisies")
    public String ajouter(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @ModelAttribute("formulaire") FormulaireSaisie formulaire,
                          @RequestParam(required = false) Long projet,
                          @RequestParam(required = false) String jour,
                          RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.ajouterSaisie(connecte.getId(), formulaire);
            redirection.addFlashAttribute("messageSucces", "Heures enregistrées.");
            return retour(feuille.getProjet().getIdProjet(), feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(projet, jour);
        }
    }

    @PostMapping("/feuille-temps/saisies/{id}/supprimer")
    public String supprimer(@AuthenticationPrincipal DetailsUtilisateur connecte,
                            @PathVariable Long id,
                            @RequestParam(required = false) Long projet,
                            @RequestParam(required = false) String jour,
                            RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.supprimerSaisie(connecte.getId(), id);
            redirection.addFlashAttribute("messageSucces", "Ligne supprimée.");
            return retour(feuille.getProjet().getIdProjet(), feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return retour(projet, jour);
        }
    }

    @PostMapping("/feuille-temps/{id}/soumettre")
    public String soumettre(@AuthenticationPrincipal DetailsUtilisateur connecte,
                            @PathVariable Long id,
                            RedirectAttributes redirection) {
        try {
            FeuilleTemps feuille = service.soumettre(connecte.getId(), id);
            redirection.addFlashAttribute("messageSucces",
                    "Feuille soumise. Elle est maintenant en attente d'approbation.");
            return retour(feuille.getProjet().getIdProjet(), feuille.getSemaineDebut().toString());
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return "redirect:/employe/feuille-temps";
        }
    }

    // ------------------------------------------------------------------ outils

    private String retour(Long idProjet, String jour) {
        StringBuilder url = new StringBuilder("redirect:/employe/feuille-temps");
        if (idProjet != null) {
            url.append("?projet=").append(idProjet);
            if (jour != null && !jour.isBlank()) {
                url.append("&jour=").append(jour);
            }
        }
        return url.toString();
    }

    private void preparer(Model model, DetailsUtilisateur connecte, Long idProjet, LocalDate reference) {
        FeuilleTemps feuille = service.feuilleDeLaSemaine(connecte.getId(), idProjet, reference);
        LocalDate aujourdhui = LocalDate.now();

        // Une entrée par journée : heures tous projets confondus, c'est ce que plafonnent les 16 h
        List<JourFeuille> joursFeuille = new ArrayList<>();
        for (LocalDate j : service.joursDeLaSemaine(feuille)) {
            BigDecimal total = service.heuresDuJour(connecte.getId(), j);
            joursFeuille.add(new JourFeuille(j, total,
                    total.compareTo(FeuilleTemps.MAXIMUM_PAR_JOUR) >= 0,
                    j.equals(aujourdhui)));
        }

        model.addAttribute("feuille", feuille);
        model.addAttribute("idProjet", idProjet);
        model.addAttribute("joursFeuille", joursFeuille);
        model.addAttribute("semainePrecedente", feuille.getSemaineDebut().minusWeeks(1));
        model.addAttribute("semaineSuivante", feuille.getSemaineDebut().plusWeeks(1));
        model.addAttribute("mesTaches", taches.mesTaches(connecte.getId()).stream()
                .filter(t -> t.getProjet().getIdProjet().equals(idProjet))
                .toList());
    }
}