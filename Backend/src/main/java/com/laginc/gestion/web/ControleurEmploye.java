package com.laginc.gestion.web;

import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.ServiceFeuilleTemps;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.ServiceTache;
import com.laginc.gestion.service.SuiviProjet;
import com.laginc.gestion.service.SuiviTache;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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

    private static final DateTimeFormatter SEMAINE =
            DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRENCH);

    private final ServiceSuivi suivi;
    private final ServiceTache taches;
    private final ServiceFeuilleTemps feuilles;

    public ControleurEmploye(ServiceSuivi suivi, ServiceTache taches, ServiceFeuilleTemps feuilles) {
        this.suivi = suivi;
        this.taches = taches;
        this.feuilles = feuilles;
    }

    @GetMapping("/tableau-bord")
    public String tableauBord(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        Long id = connecte.getId();

        List<Tache> mesTaches = taches.mesTaches(id);
        List<Projet> mesProjets = suivi.projetsDeLEmploye(id);

        // Feuille de la semaine en cours, sans la créer : consulter son tableau
        // de bord ne doit pas ouvrir une feuille vide en base.
        LocalDate lundi = feuilles.lundiDeLaSemaine(LocalDate.now());
        FeuilleTemps feuille = feuilles.mesFeuilles(id).stream()
                .filter(f -> f.getSemaineDebut().equals(lundi))
                .findFirst()
                .orElse(null);

        List<SuiviProjet> suivis = new ArrayList<>();
        for (Projet p : mesProjets) {
            suivis.add(suivi.suiviDe(p));
            if (suivis.size() == 5) {
                break;
            }
        }

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("libelleSemaine", lundi.format(SEMAINE));
        model.addAttribute("heuresSemaine", feuille == null ? BigDecimal.ZERO : feuille.getTotalHeures());
        model.addAttribute("nbTaches", mesTaches.size());
        model.addAttribute("nbProjetsActifs", mesProjets.stream()
                .filter(p -> p.getStatutProjet() == StatutProjet.ACTIF)
                .count());
        model.addAttribute("feuille", feuille);
        model.addAttribute("suivis", suivis);
        model.addAttribute("tachesOuvertes", mesTaches.stream()
                .filter(t -> !t.isTerminee())
                .limit(6)
                .toList());
        return "employe/tableau-bord";
    }

    /**
     * US-05 : les tâches affectées, en lecture seule.
     * US-11 : chacune avec ses heures estimées et celles réellement déclarées.
     */
    @GetMapping("/mes-taches")
    public String mesTaches(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        List<SuiviTache> suivis = new ArrayList<>();
        for (Tache tache : taches.mesTaches(connecte.getId())) {
            suivis.add(new SuiviTache(tache, suivi.progressionTache(tache)));
        }
        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("suivis", suivis);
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