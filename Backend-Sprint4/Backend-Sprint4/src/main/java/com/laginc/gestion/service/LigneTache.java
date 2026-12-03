package com.laginc.gestion.service;

import com.laginc.gestion.modele.Tache;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Une tâche prête à afficher, avec ses heures déjà calculées (US-11, US-12).
 *
 * Estimé : l'enveloppe saisie par le gestionnaire sur la tâche.
 * Réel   : heures déclarées sur la tâche ET sur toutes ses sous-tâches,
 *          puisque les sous-tâches se répartissent l'enveloppe de leur parente.
 */
public class LigneTache {

    private final Tache tache;
    private final BigDecimal estime;
    private final BigDecimal reel;

    public LigneTache(Tache tache, BigDecimal reel) {
        this.tache = tache;
        this.estime = tache.getHeuresEstimees() == null ? BigDecimal.ZERO : tache.getHeuresEstimees();
        this.reel = reel == null ? BigDecimal.ZERO : reel;
    }

    public Tache getTache() { return tache; }
    public int getNiveau() { return tache.getNiveau(); }
    public BigDecimal getEstime() { return estime; }
    public BigDecimal getReel() { return reel; }

    /** Réel moins estimé : positif quand l'estimé est dépassé. */
    public BigDecimal getEcart() { return reel.subtract(estime); }

    public boolean isDepasse() { return reel.compareTo(estime) > 0; }

    /** Part de l'enveloppe consommée, plafonnée à 100 pour la barre de progression. */
    public int getPourcentage() {
        if (estime.signum() == 0) {
            return reel.signum() > 0 ? 100 : 0;
        }
        int p = reel.multiply(BigDecimal.valueOf(100)).divide(estime, 0, RoundingMode.HALF_UP).intValue();
        return Math.min(p, 100);
    }
}
