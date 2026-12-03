package com.laginc.gestion.web;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.securite.DetailsUtilisateur;
import com.laginc.gestion.service.LigneTache;
import com.laginc.gestion.service.RegleException;
import com.laginc.gestion.service.ServiceProjet;
import com.laginc.gestion.service.ServiceTache;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** US-13 : avancement d'un projet en tableau Kanban (Backlog, Ready, In progress, In review, Done). */
@Controller
@RequestMapping("/gestionnaire")
public class ControleurKanban {

    private final ServiceTache taches;
    private final ServiceProjet projets;

    public ControleurKanban(ServiceTache taches, ServiceProjet projets) {
        this.taches = taches;
        this.projets = projets;
    }

    @GetMapping("/kanban")
    public String kanban(@RequestParam(name = "projet", required = false) Long idProjet,
                         @AuthenticationPrincipal DetailsUtilisateur connecte,
                         Model model) {
        List<Projet> mesProjets = projets.mesProjets(connecte.getId());
        model.addAttribute("mesProjets", mesProjets);
        model.addAttribute("statuts", StatutTache.values());

        Projet projet = mesProjets.stream()
                .filter(p -> p.getIdProjet().equals(idProjet))
                .findFirst()
                .orElse(mesProjets.isEmpty() ? null : mesProjets.get(0));
        model.addAttribute("projet", projet);
        if (projet == null) {
            return "gestionnaire/kanban";
        }

        Map<StatutTache, List<LigneTache>> colonnes = new LinkedHashMap<>();
        for (StatutTache s : StatutTache.values()) {
            colonnes.put(s, new ArrayList<>());
        }
        List<LigneTache> lignes = taches.arbre(projet.getIdProjet());
        lignes.forEach(l -> colonnes.get(l.getTache().getStatutTache()).add(l));
        long terminees = colonnes.get(StatutTache.TERMINEE).size();

        model.addAttribute("colonnes", colonnes);
        model.addAttribute("nbTaches", lignes.size());
        model.addAttribute("avancement", lignes.isEmpty() ? 0 : Math.round(terminees * 100.0 / lignes.size()));
        return "gestionnaire/kanban";
    }

    /**
     * Appelé par le Kanban quand une carte change de colonne.
     * Réponse en texte brut : le message d'erreur est affiché tel quel et la carte revient à sa place.
     */
    @PostMapping(value = "/taches/{id}/statut", produces = MediaType.TEXT_PLAIN_VALUE)
    @ResponseBody
    public ResponseEntity<String> changerStatut(@PathVariable("id") Long id,
                                                @RequestParam("statut") String statut,
                                                @AuthenticationPrincipal DetailsUtilisateur connecte) {
        try {
            taches.changerStatut(id, statut, connecte.getId());
            return ResponseEntity.ok("ok");
        } catch (RegleException e) {
            return ResponseEntity.badRequest().contentType(MediaType.TEXT_PLAIN).body(e.getMessage());
        }
    }
}
