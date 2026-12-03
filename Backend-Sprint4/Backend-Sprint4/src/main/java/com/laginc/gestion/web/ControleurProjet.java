package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.FormulaireProjet;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.LigneTache;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceTache;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

/** Création, modification et consultation des projets (US-01, US-05, US-06). */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurProjet {

    private static final String LISTE = "redirect:/gestionnaire/projets";

    private final ServiceProjet service;
    private final ServiceTache taches;
    private final ServiceFeuilleTemps temps;

    public ControleurProjet(ServiceProjet service, ServiceTache taches, ServiceFeuilleTemps temps) {
        this.service = service;
        this.taches = taches;
        this.temps = temps;
    }

    @GetMapping("/projets")
    public String liste(@RequestParam(name = "q", required = false) String q,
                        @RequestParam(name = "statut", required = false) String statut,
                        @RequestParam(name = "mesProjets", required = false) Boolean mesProjets,
                        @AuthenticationPrincipal DetailsUtilisateur connecte,
                        Model model) {
        boolean seulementLesMiens = Boolean.TRUE.equals(mesProjets);
        List<Projet> projets = service.lister(q, statut, seulementLesMiens, connecte.getId());
        Map<Long, BigDecimal> heuresReelles = new HashMap<>();
        projets.forEach(p -> heuresReelles.put(p.getIdProjet(), temps.heuresReellesProjet(p.getIdProjet())));
        model.addAttribute("projets", projets);
        model.addAttribute("heuresReelles", heuresReelles);
        model.addAttribute("q", q);
        model.addAttribute("statut", statut);
        model.addAttribute("mesProjets", seulementLesMiens);
        return "gestionnaire/projets";
    }

    /**
     * Détail d'un projet : dates choisies par le gestionnaire, heures estimées et réelles,
     * arbre des tâches. Tout gestionnaire peut le consulter ; seul le responsable peut le modifier (US-05).
     */
    @GetMapping("/projets/{id}")
    public String detail(@PathVariable("id") Long id,
                         @AuthenticationPrincipal DetailsUtilisateur connecte,
                         Model model,
                         RedirectAttributes redirection) {
        Projet p;
        try {
            p = service.trouver(id);
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return LISTE;
        }
        if (p.isEstTemplate()) {
            return "redirect:/gestionnaire/modeles";
        }
        preparerSuivi(p, model);
        model.addAttribute("modifiable", p.estGerePar(connecte.getId()));
        return "gestionnaire/projet-detail";
    }

    /** US-12 : heures estimées et réelles par tâche, avec le graphique. */
    @GetMapping("/estime-reel")
    public String estimeReel(@RequestParam(name = "projet", required = false) Long idProjet,
                             @AuthenticationPrincipal DetailsUtilisateur connecte,
                             Model model) {
        List<Projet> mesProjets = service.mesProjets(connecte.getId());
        model.addAttribute("mesProjets", mesProjets);
        Projet p = mesProjets.stream().filter(x -> x.getIdProjet().equals(idProjet)).findFirst()
                .orElse(mesProjets.isEmpty() ? null : mesProjets.get(0));
        model.addAttribute("projet", p);
        List<Map<String, Object>> graphique = new java.util.ArrayList<>();
        if (p != null) {
            preparerSuivi(p, model);
            @SuppressWarnings("unchecked")
            List<LigneTache> lignes = (List<LigneTache>) model.getAttribute("lignes");
            for (LigneTache l : lignes) {
                Map<String, Object> point = new java.util.LinkedHashMap<>();
                point.put("nom", "  ".repeat(l.getNiveau()) + l.getTache().getNomTache());
                point.put("estime", l.getEstime().doubleValue());
                point.put("reel", l.getReel().doubleValue());
                graphique.add(point);
            }
        }
        model.addAttribute("graphique", graphique);
        return "gestionnaire/estime-reel";
    }

    /** US-14 : sauvegarder ce projet comme modèle. */
    @PostMapping("/projets/{id}/modele")
    public String sauvegarderModele(@PathVariable("id") Long id,
                                    @RequestParam(name = "nomModele", required = false) String nomModele,
                                    @AuthenticationPrincipal DetailsUtilisateur connecte,
                                    RedirectAttributes redirection) {
        try {
            Projet modele = service.sauvegarderCommeModele(id, nomModele, connecte.getId());
            redirection.addFlashAttribute("messageSucces",
                    "Le modèle « " + modele.getTitre() + " » (" + modele.getCodeProjet() + ") a été créé.");
            return "redirect:/gestionnaire/modeles";
        } catch (RegleException e) {
            redirection.addFlashAttribute("messageErreur", e.getMessage());
            return "redirect:/gestionnaire/projets/" + id;
        }
    }

    /** Chiffres communs au détail du projet et à la page « Estimé vs réel ». */
    private void preparerSuivi(Projet p, Model model) {
        List<LigneTache> lignes = taches.arbre(p.getIdProjet());
        BigDecimal reel = temps.heuresReellesProjet(p.getIdProjet());
        BigDecimal estime = lignes.stream()
                .filter(l -> l.getNiveau() == 0)
                .map(LigneTache::getEstime)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal budget = p.getHeuresEstimeesTotales() == null ? BigDecimal.ZERO : p.getHeuresEstimeesTotales();
        long terminees = lignes.stream().filter(l -> l.getTache().isTerminee()).count();

        model.addAttribute("projet", p);
        model.addAttribute("lignes", lignes);
        model.addAttribute("heuresReelles", reel);
        model.addAttribute("estimeTaches", estime);
        model.addAttribute("budget", budget);
        model.addAttribute("ecart", reel.subtract(estime));
        model.addAttribute("pourcentageBudget", pourcentage(reel, budget));
        model.addAttribute("budgetDepasse", budget.signum() > 0 && reel.compareTo(budget) > 0);
        model.addAttribute("avancement", lignes.isEmpty() ? 0 : Math.round(terminees * 100.0 / lignes.size()));
        model.addAttribute("nbTerminees", terminees);
    }

    private static int pourcentage(BigDecimal partie, BigDecimal tout) {
        if (tout.signum() == 0) {
            return 0;
        }
        return partie.multiply(BigDecimal.valueOf(100)).divide(tout, 0, RoundingMode.HALF_UP).intValue();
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