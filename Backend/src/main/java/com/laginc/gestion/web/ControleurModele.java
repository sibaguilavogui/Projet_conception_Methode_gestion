package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceModele;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Modèles de projets : consultation, création depuis un projet, réutilisation. */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurModele {

    private static final String LISTE = "redirect:/gestionnaire/modeles";

    private final ServiceModele service;

    public ControleurModele(ServiceModele service) {
        this.service = service;
    }

    @GetMapping("/modeles")
    public String liste(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        List<Projet> modeles = service.lister();

        List<ApercuModele> apercus = new ArrayList<>();
        for (Projet m : modeles) {
            apercus.add(new ApercuModele(m,
                    service.compterTaches(m.getIdProjet()),
                    service.heuresRacines(m.getIdProjet())));
        }

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("modeles", apercus);
        return "gestionnaire/modeles";
    }

    /** Première porte : depuis la liste des projets. */
    @PostMapping("/projets/{id}/modele")
    public String enregistrerCommeModele(@PathVariable("id") Long id,
                                         @AuthenticationPrincipal DetailsUtilisateur connecte,
                                         RedirectAttributes redirection) {
        try {
            Projet m = service.enregistrerCommeModele(id, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le modèle " + m.getCodeProjet() + " a été créé à partir de ce projet.");
            return LISTE;
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return "redirect:/gestionnaire/projets";
        }
    }

    @PostMapping("/modeles/{id}/instancier")
    public String instancier(@PathVariable("id") Long id,
                             @RequestParam("code") String code,
                             @RequestParam("titre") String titre,
                             @RequestParam("dateEcheance") String dateEcheance,
                             @AuthenticationPrincipal DetailsUtilisateur connecte,
                             RedirectAttributes redirection) {
        try {
            Projet p = service.creerDepuisModele(id, code, titre, dateEcheance, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le projet " + p.getCodeProjet() + " a été créé à partir du modèle.");
            return "redirect:/gestionnaire/projets";
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return LISTE;
        }
    }

    @PostMapping("/modeles/{id}/supprimer")
    public String supprimer(@PathVariable("id") Long id,
                            @RequestParam(name = "confirmation", required = false) String confirmation,
                            @AuthenticationPrincipal DetailsUtilisateur connecte,
                            RedirectAttributes redirection) {
        try {
            String code = service.supprimer(id, confirmation, connecte.getId());
            redirection.addFlashAttribute("messageSucces", "Le modèle " + code + " a été supprimé.");
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
        }
        return LISTE;
    }

    /** Un modèle et ses deux chiffres d'en-tête, pour l'affichage. */
    public static class ApercuModele {
        private final Projet projet;
        private final int nombreTaches;
        private final java.math.BigDecimal heures;

        public ApercuModele(Projet projet, int nombreTaches, java.math.BigDecimal heures) {
            this.projet = projet;
            this.nombreTaches = nombreTaches;
            this.heures = heures;
        }

        public Projet getProjet() { return projet; }
        public int getNombreTaches() { return nombreTaches; }
        public java.math.BigDecimal getHeures() { return heures; }
    }
}