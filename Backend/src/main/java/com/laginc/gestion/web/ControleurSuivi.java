package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.LigneSuivi;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.SuiviProjet;
import com.laginc.gestion.service.SuiviTache;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** US-12 : estimé contre réel, un projet à la fois. */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurSuivi {

    private final ServiceProjet projets;
    private final ServiceSuivi suivi;

    public ControleurSuivi(ServiceProjet projets, ServiceSuivi suivi) {
        this.projets = projets;
        this.suivi = suivi;
    }

    @GetMapping("/estime-reel")
    public String estimeReel(@AuthenticationPrincipal DetailsUtilisateur connecte,
                             @RequestParam(required = false) Long projet,
                             Model model) {
        Long moi = connecte.getId();

        // US-05 : écran de consultation, donc tous les projets, pas seulement
        // les siens. La liste présente les siens d'abord, puis ceux des autres.
        List<Projet> tous = projets.lister(null, null, false, moi);
        List<Projet> miens = tous.stream().filter(p -> p.estGerePar(moi)).toList();
        List<Projet> autres = tous.stream().filter(p -> !p.estGerePar(moi)).toList();

        Long idProjet = projet;
        if (idProjet == null) {
            if (!miens.isEmpty()) {
                idProjet = miens.get(0).getIdProjet();
            } else if (!tous.isEmpty()) {
                idProjet = tous.get(0).getIdProjet();
            }
        }

        SuiviProjet choisi = idProjet == null ? null : suivi.suiviDe(projets.trouver(idProjet));

        // Échelle du graphique : la plus grande valeur du projet, estimé ou réel.
        List<LigneSuivi> lignes = new ArrayList<>();
        BigDecimal echelle = BigDecimal.ZERO;
        if (choisi != null) {
            for (SuiviTache l : choisi.getTaches()) {
                echelle = echelle.max(l.getProgression().getEstime())
                        .max(l.getProgression().getTotalReel());
            }
            for (SuiviTache l : choisi.getTaches()) {
                lignes.add(new LigneSuivi(l, echelle));
            }
        }

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("mesProjets", miens);
        model.addAttribute("autresProjets", autres);
        model.addAttribute("idProjet", idProjet);
        model.addAttribute("suivi", choisi);
        model.addAttribute("lignes", lignes);
        model.addAttribute("echelle", echelle);
        return "gestionnaire/estime-reel";
    }
}
