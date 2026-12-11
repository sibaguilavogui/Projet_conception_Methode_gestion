package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.ColonneKanban;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.Progression;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceSuivi;
import com.laginc.gestion.service.ServiceTache;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** US-04 : tableau Kanban, une colonne par statut, déplacement par glisser-déposer. */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurKanban {

    private final ServiceTache taches;
    private final ServiceProjet projets;
    private final ServiceSuivi suivi;

    public ControleurKanban(ServiceTache taches, ServiceProjet projets, ServiceSuivi suivi) {
        this.taches = taches;
        this.projets = projets;
        this.suivi = suivi;
    }

    @GetMapping("/kanban")
    public String kanban(@AuthenticationPrincipal DetailsUtilisateur connecte,
                         @RequestParam(required = false) Long projet,
                         Model model) {
        List<Projet> mesProjets = projets.mesProjets(connecte.getId());

        Long idProjet = projet;
        if (idProjet == null && !mesProjets.isEmpty()) {
            idProjet = mesProjets.get(0).getIdProjet();
        }

        List<Tache> tachesDuProjet = idProjet == null
                ? List.of()
                : taches.tachesDuProjet(idProjet);

        List<ColonneKanban> colonnes = new ArrayList<>();
        for (StatutTache statut : StatutTache.values()) {
            colonnes.add(new ColonneKanban(statut, tachesDuProjet.stream()
                    .filter(t -> t.getStatutTache() == statut)
                    .toList()));
        }

        // US-13 : l'avancement affiché ici est celui de tout le reste de
        // l'application — pondéré par les heures, sur les tâches racines.
        // Le compter en cartes donnerait un autre chiffre pour le même projet.
        Progression progression = idProjet == null
                ? null
                : suivi.suiviDe(projets.trouver(idProjet)).getProgression();

        model.addAttribute("utilisateurConnecte", connecte);
        model.addAttribute("mesProjets", mesProjets);
        model.addAttribute("idProjet", idProjet);
        model.addAttribute("colonnes", colonnes);
        model.addAttribute("nbTaches", tachesDuProjet.size());
        // Fait complémentaire, et non un second pourcentage : il saute aux yeux
        // quand une tâche traîne alors que l'avancement affiche 100 %.
        model.addAttribute("nbFinies", tachesDuProjet.stream().filter(Tache::isTerminee).count());
        model.addAttribute("progression", progression);
        return "gestionnaire/kanban";
    }

    /**
     * Appelé par kanban.js au relâchement d'une carte.
     * Réponse vide si tout va bien, message court en texte brut sinon :
     * c'est ce que le script affiche avant de remettre la carte en place.
     */
    @PostMapping(value = "/taches/{id}/statut", produces = MediaType.TEXT_PLAIN_VALUE)
    @ResponseBody
    public ResponseEntity<String> changerStatut(@AuthenticationPrincipal DetailsUtilisateur connecte,
                                                @PathVariable Long id,
                                                @RequestParam String statut) {
        try {
            taches.changerStatut(id, statut, connecte.getId());
            return ResponseEntity.ok("");
        } catch (RegleException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}