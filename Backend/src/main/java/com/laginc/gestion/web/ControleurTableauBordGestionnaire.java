package com.laginc.gestion.web;

import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.ServiceTache;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Tableau de bord du gestionnaire : ses projets, ses tâches, ses approbations. */
@Controller
public class ControleurTableauBordGestionnaire {

    private final ServiceProjet projets;
    private final ServiceTache taches;
    private final ServiceSuivi suivi;

    public ControleurTableauBordGestionnaire(ServiceProjet projets, ServiceTache taches, ServiceSuivi suivi) {
        this.projets = projets;
        this.taches = taches;
        this.suivi = suivi;
    }

    @GetMapping("/gestionnaire/tableau-bord")
    public String afficher(@AuthenticationPrincipal DetailsUtilisateur connecte, Model model) {
        Long id = connecte.getId();

        model.addAttribute("projetsRecents", projets.mesProjets(id));
        model.addAttribute("nbActifs", projets.compterMesProjets(id, StatutProjet.ACTIF));
        model.addAttribute("nbEnAttente", projets.compterMesProjets(id, StatutProjet.EN_ATTENTE));
        model.addAttribute("nbCompletes", projets.compterMesProjets(id, StatutProjet.COMPLETE));
        model.addAttribute("nbEnRetard", projets.compterMesProjetsEnRetard(id));
        model.addAttribute("nbTachesOuvertes", taches.compterOuvertes(id));

        // US-12 : tâches dont le réel déborde de l'enveloppe estimée.
        // Le compteur de feuilles à approuver n'est plus posé ici : il vient
        // de AvisGlobal, comme sur toutes les autres pages.
        model.addAttribute("nbTachesDepassement", suivi.compterTachesEnDepassement(id));

        model.addAttribute("semaine", semaineCourante());
        return "gestionnaire/tableau-bord";
    }

    private String semaineCourante() {
        LocalDate lundi = LocalDate.now().with(DayOfWeek.MONDAY);
        return lundi.format(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.CANADA_FRENCH));
    }
}