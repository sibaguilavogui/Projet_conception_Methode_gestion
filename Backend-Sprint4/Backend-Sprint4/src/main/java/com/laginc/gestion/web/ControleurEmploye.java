package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.ServiceTache;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Écrans de consultation de l'employé (US-05, US-07, US-11, US-12). */
@Controller
@RequestMapping("/employe")
public class ControleurEmploye {

    private final ServiceSuivi suivi;
    private final ServiceTache taches;

    public ControleurEmploye(ServiceSuivi suivi, ServiceTache taches) {
        this.suivi = suivi;
        this.taches = taches;
    }

    /** US-05 : les tâches affectées, en lecture seule. */
    @GetMapping("/mes-taches")
    public String mesTaches(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("taches", taches.mesTaches(connecte.getId()));
        return "employe/mes-taches";
    }

    /** US-07 et US-11 : recherche par code ou nom, filtre par statut. US-12 : réel contre budget. */
    @GetMapping("/projets")
    public String projets(@AuthenticationPrincipal DetailsUtilisateur connecte,
                          @RequestParam(required = false) String q,
                          @RequestParam(required = false) String statut,
                          Model model) {
        String recherche = q == null ? "" : q.trim().toLowerCase();

        List<Projet> projets = suivi.projetsDeLEmploye(connecte.getId()).stream()
                .filter(p -> recherche.isEmpty()
                        || p.getCodeProjet().toLowerCase().contains(recherche)
                        || p.getTitre().toLowerCase().contains(recherche))
                .filter(p -> statut == null || statut.isBlank()
                        || p.getStatutProjet().name().equals(statut))
                .toList();

        Map<Long, BigDecimal> heuresReelles = new LinkedHashMap<>();
        for (Projet p : projets) {
            heuresReelles.put(p.getIdProjet(), suivi.heuresReellesProjet(p.getIdProjet()));
        }

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("projets", projets);
        model.addAttribute("heuresReelles", heuresReelles);
        model.addAttribute("q", q);
        model.addAttribute("statut", statut);
        return "employe/projets";
    }
}