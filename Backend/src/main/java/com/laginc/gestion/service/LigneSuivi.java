package com.laginc.gestion.service;

import com.laginc.gestion.modele.Tache;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Une ligne du tableau « Estimé vs réel », avec la longueur de ses deux barres
 * déjà calculée.
 *
 * Les pourcentages sont posés ici et non dans le gabarit : ils dépendent de
 * l'échelle du graphique, c'est-à-dire de la plus grande valeur du projet, et
 * faire cette arithmétique dans Thymeleaf se paie toujours au prix fort.
 */
public class LigneSuivi {

    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private final SuiviTache suivi;
    private final int pourcentEstime;
    private final int pourcentReel;

    public LigneSuivi(SuiviTache suivi, BigDecimal echelle) {
        this.suivi = suivi;
        this.pourcentEstime = part(suivi.getProgression().getEstime(), echelle);
        this.pourcentReel = part(suivi.getProgression().getTotalReel(), echelle);
    }

    private static int part(BigDecimal valeur, BigDecimal echelle) {
        if (valeur == null || echelle == null || echelle.compareTo(BigDecimal.ZERO) <= 0) {
            return 0;
        }
        return valeur.multiply(CENT)
                .divide(echelle, 0, RoundingMode.HALF_UP)
                .min(CENT)
                .max(BigDecimal.ZERO)
                .intValue();
    }

    public Tache getTache() { return suivi.getTache(); }

    public Progression getProgression() { return suivi.getProgression(); }

    public int getNiveau() { return suivi.getNiveau(); }

    public int getPourcentEstime() { return pourcentEstime; }

    public int getPourcentReel() { return pourcentReel; }
}
