package com.laginc.gestion.service;

import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutApprobation;
import com.laginc.gestion.modele.Tache;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation et suivi (US-05, US-07, US-11, US-12) : périmètre visible par
 * un employé, heures réelles face aux estimations, et avancement du travail.
 */
@Service
public class ServiceSuivi {

    private final SaisieTempsDepot saisies;
    private final ServiceTache taches;

    public ServiceSuivi(SaisieTempsDepot saisies, ServiceTache taches) {
        this.saisies = saisies;
        this.taches = taches;
    }

    // ------------------------------------------------------------------ heures

    /** Toutes les heures déclarées sur une tâche, approuvées ou non. */
    @Transactional(readOnly = true)
    public BigDecimal heuresReelles(Long idTache) {
        return zeroSiNul(saisies.totalHeuresTache(idTache));
    }

    /** Toutes les heures déclarées sur un projet, approuvées ou non. */
    @Transactional(readOnly = true)
    public BigDecimal heuresReellesProjet(Long idProjet) {
        return zeroSiNul(saisies.totalHeuresProjet(idProjet));
    }

    /** US-12 : seules les heures validées par le gestionnaire font foi. */
    @Transactional(readOnly = true)
    public BigDecimal heuresApprouvees(Long idTache) {
        return zeroSiNul(saisies.totalApprouveTache(idTache, StatutApprobation.APPROUVEE));
    }

    @Transactional(readOnly = true)
    public BigDecimal heuresApprouveesProjet(Long idProjet) {
        return zeroSiNul(saisies.totalApprouveProjet(idProjet, StatutApprobation.APPROUVEE));
    }

    // ------------------------------------------------------------------ périmètre

    /** US-05 : projets dans lesquels au moins une tâche est affectée à cet employé. */
    @Transactional(readOnly = true)
    public List<Projet> projetsDeLEmploye(Long idEmploye) {
        Map<Long, Projet> uniques = new LinkedHashMap<>();
        for (Tache t : taches.mesTaches(idEmploye)) {
            uniques.putIfAbsent(t.getProjet().getIdProjet(), t.getProjet());
        }
        return uniques.values().stream()
                .sorted((a, b) -> a.getCodeProjet().compareTo(b.getCodeProjet()))
                .toList();
    }

    // ------------------------------------------------------------------ progression

    /** US-12 : le projet, puis chacune de ses tâches, avec leurs deux mesures. */
    @Transactional(readOnly = true)
    public SuiviProjet suiviDe(Projet projet) {
        List<Tache> arbre = taches.tachesDuProjet(projet.getIdProjet());

        List<SuiviTache> lignes = new ArrayList<>();
        for (Tache t : arbre) {
            lignes.add(new SuiviTache(t, progressionTache(t)));
        }

        // L'avancement se mesure sur les tâches racines : leurs enveloppes couvrent
        // déjà toute la descendance, les additionner toutes compterait deux fois.
        BigDecimal faites = BigDecimal.ZERO;
        BigDecimal estimeTaches = BigDecimal.ZERO;
        for (Tache t : arbre) {
            if (t.isRacine()) {
                faites = faites.add(heuresFaites(t));
                estimeTaches = estimeTaches.add(enveloppe(t));
            }
        }

        BigDecimal approuve = heuresApprouveesProjet(projet.getIdProjet());
        BigDecimal total = heuresReellesProjet(projet.getIdProjet());

        Progression progression = new Progression(
                zeroSiNul(projet.getHeuresEstimeesTotales()),
                estimeTaches,
                approuve,
                total.subtract(approuve),
                faites);

        return new SuiviProjet(projet, progression, lignes);
    }

    /** US-12 : tâches du gestionnaire dont les heures réelles débordent de l'enveloppe. */
    @Transactional(readOnly = true)
    public long compterTachesEnDepassement(Long idGestionnaire) {
        return taches.lister(idGestionnaire, null, null, null).stream()
                .filter(t -> progressionTache(t).isDepassement())
                .count();
    }

    @Transactional(readOnly = true)
    public Progression progressionTache(Tache tache) {
        BigDecimal estime = enveloppe(tache);
        BigDecimal approuve = approuveArbre(tache);
        BigDecimal total = reelArbre(tache);
        return new Progression(estime, estime, approuve, total.subtract(approuve), heuresFaites(tache));
    }

    /**
     * Heures considérées comme faites : une tâche finie vaut toute son enveloppe,
     * sinon on additionne ce que ses sous-tâches ont terminé.
     */
    private BigDecimal heuresFaites(Tache tache) {
        if (tache.isTerminee()) {
            return enveloppe(tache);
        }
        BigDecimal total = BigDecimal.ZERO;
        for (Tache enfant : tache.getSousTaches()) {
            total = total.add(heuresFaites(enfant));
        }
        // Filet pour les données antérieures à la règle d'enveloppe : des
        // sous-tâches plus lourdes que leur parent donneraient un avancement
        // supérieur à 100 %, silencieusement écrêté à l'affichage.
        return total.min(enveloppe(tache));
    }

    /** Heures approuvées de la tâche et de toute sa descendance. */
    private BigDecimal approuveArbre(Tache tache) {
        BigDecimal total = heuresApprouvees(tache.getIdTache());
        for (Tache enfant : tache.getSousTaches()) {
            total = total.add(approuveArbre(enfant));
        }
        return total;
    }

    /** Heures déclarées de la tâche et de toute sa descendance. */
    private BigDecimal reelArbre(Tache tache) {
        BigDecimal total = heuresReelles(tache.getIdTache());
        for (Tache enfant : tache.getSousTaches()) {
            total = total.add(reelArbre(enfant));
        }
        return total;
    }

    private BigDecimal enveloppe(Tache tache) {
        return zeroSiNul(tache.getHeuresEstimees());
    }

    private static BigDecimal zeroSiNul(BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }
}