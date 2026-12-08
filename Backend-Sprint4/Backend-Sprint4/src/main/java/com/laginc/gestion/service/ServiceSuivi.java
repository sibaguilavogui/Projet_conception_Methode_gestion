package com.laginc.gestion.service;

import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.Tache;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Consultation et suivi (US-05, US-07, US-11, US-12) : périmètre visible par
 * un employé, et heures réellement déclarées face aux estimations.
 */
@Service
public class ServiceSuivi {

    private final SaisieTempsDepot saisies;
    private final ServiceTache taches;

    public ServiceSuivi(SaisieTempsDepot saisies, ServiceTache taches) {
        this.saisies = saisies;
        this.taches = taches;
    }

    /** US-12 : heures réellement déclarées sur une tâche. */
    @Transactional(readOnly = true)
    public BigDecimal heuresReelles(Long idTache) {
        BigDecimal total = saisies.totalHeuresTache(idTache);
        return total == null ? BigDecimal.ZERO : total;
    }

    /** US-12 : heures réellement déclarées sur un projet entier. */
    @Transactional(readOnly = true)
    public BigDecimal heuresReellesProjet(Long idProjet) {
        BigDecimal total = saisies.totalHeuresProjet(idProjet);
        return total == null ? BigDecimal.ZERO : total;
    }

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
}