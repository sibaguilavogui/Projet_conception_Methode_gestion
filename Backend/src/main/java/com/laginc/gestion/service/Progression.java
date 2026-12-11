package com.laginc.gestion.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * US-12 : deux mesures distinctes, qui ne disent pas la même chose.
 * La consommation compare les heures réelles à l'enveloppe ; l'avancement
 * dit quelle part du travail est finie, pondérée par les heures estimées.
 * Une tâche peut être à 120 % de consommation et à moitié faite.
 */
public class Progression {

    private static final BigDecimal CENT = new BigDecimal("100");

    private final BigDecimal estime;
    private final BigDecimal estimeAvancement;
    private final BigDecimal approuve;
    private final BigDecimal enAttente;
    private final BigDecimal faites;

    public Progression(BigDecimal estime, BigDecimal estimeAvancement,
                       BigDecimal approuve, BigDecimal enAttente, BigDecimal faites) {
        this.estime = zeroSiNul(estime);
        this.estimeAvancement = zeroSiNul(estimeAvancement);
        this.approuve = zeroSiNul(approuve);
        this.enAttente = zeroSiNul(enAttente);
        this.faites = zeroSiNul(faites);
    }

    public BigDecimal getEstime() { return estime; }
    public BigDecimal getEstimeAvancement() { return estimeAvancement; }
    public BigDecimal getApprouve() { return approuve; }
    public BigDecimal getEnAttente() { return enAttente; }
    public BigDecimal getFaites() { return faites; }
    public BigDecimal getTotalReel() { return approuve.add(enAttente); }

    /** Segment plein de la barre : ce qui est validé. */
    public int getPourcentApprouve() {
        return pourcent(approuve, estime);
    }

    /** Segment hachuré : soumis mais pas encore tranché, tronqué pour tenir dans la barre. */
    public int getPourcentEnAttente() {
        int reste = Math.max(100 - getPourcentApprouve(), 0);
        return Math.min(pourcent(enAttente, estime), reste);
    }

    public int getPourcentAvancement() {
        return pourcent(faites, estimeAvancement);
    }

    /**
     * US-11 et US-12 : l'écart entre l'enveloppe et le réel déclaré.
     * Positif, il reste des heures ; négatif, l'enveloppe est dépassée.
     */
    public BigDecimal getEcart() {
        return estime.subtract(getTotalReel());
    }

    /**
     * US-12 : l'écart tel qu'on le lit dans un tableau de suivi, réel moins
     * estimé. Négatif tant qu'on consomme moins que prévu, positif en dépassement.
     * C'est le signe inverse de getEcart(), qui répond lui à « combien reste-t-il ».
     */
    public BigDecimal getEcartTaches() {
        return getTotalReel().subtract(estimeAvancement);
    }

    /** Part de l'estimation déjà consommée, approuvée et en attente confondues. */
    public int getPourcentConsomme() {
        return pourcent(getTotalReel(), estime);
    }

    /** Les heures réelles débordent de l'enveloppe. */
    public boolean isDepassement() {
        return estime.compareTo(BigDecimal.ZERO) > 0
                && getTotalReel().compareTo(estime) > 0;
    }

    /** Part du budget du projet qui n'est encore confiée à aucune tâche racine. */
    public BigDecimal getResteARepartir() {
        return estime.subtract(estimeAvancement);
    }

    /** Les tâches racines réclament plus d'heures que le budget du projet. */
    public boolean isBudgetDepasse() {
        return estimeAvancement.compareTo(estime) > 0;
    }

    public boolean isSansEstimation() {
        return estime.compareTo(BigDecimal.ZERO) <= 0;
    }

    private static int pourcent(BigDecimal part, BigDecimal total) {
        if (total == null || total.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        return part.multiply(CENT)
                .divide(total, 0, RoundingMode.HALF_UP)
                .min(CENT)
                .max(BigDecimal.ZERO)
                .intValue();
    }

    private static BigDecimal zeroSiNul(BigDecimal valeur) {
        return valeur == null ? BigDecimal.ZERO : valeur;
    }
}