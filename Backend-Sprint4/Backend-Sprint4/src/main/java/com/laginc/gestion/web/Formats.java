package com.laginc.gestion.web;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Mise en forme pour les pages, appelée dans les gabarits avec ${@fmt.h(...)}.
 * Les heures s'affichent à la québécoise : « 7,5 » et non « 7.50 ».
 */
@Component("fmt")
public class Formats {

    private static final Locale FR = Locale.CANADA_FRENCH;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", FR);
    private static final DateTimeFormatter JOUR_COURT = DateTimeFormatter.ofPattern("EEE", FR);
    private static final DateTimeFormatter JOUR_MOIS = DateTimeFormatter.ofPattern("d MMM", FR);

    /** Heures : 7,5 – 8 – 0. */
    public String h(BigDecimal valeur) {
        if (valeur == null || valeur.signum() == 0) {
            return "0";
        }
        return valeur.setScale(2, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    /** Heures à mettre dans un champ de saisie : vide quand il n'y a rien. */
    public String saisie(BigDecimal valeur) {
        return valeur == null || valeur.signum() == 0 ? "" : h(valeur);
    }

    /** Écart signé : +3 ou −2,5. */
    public String ecart(BigDecimal valeur) {
        if (valeur == null || valeur.signum() == 0) {
            return "0";
        }
        return (valeur.signum() > 0 ? "+" : "−") + h(valeur.abs());
    }

    public String date(LocalDate d) {
        return d == null ? "—" : d.format(DATE);
    }

    /** « dim. », « lun. »… */
    public String jourCourt(LocalDate d) {
        return d.format(JOUR_COURT);
    }

    /** « 22 nov. » */
    public String jourMois(LocalDate d) {
        return d.format(JOUR_MOIS);
    }

    /** « Semaine du 22 au 28 nov. 2026 » */
    public String semaine(LocalDate debut) {
        LocalDate fin = debut.plusDays(6);
        String deb = debut.getMonth() == fin.getMonth()
                ? String.valueOf(debut.getDayOfMonth())
                : debut.format(JOUR_MOIS);
        return "Semaine du " + deb + " au " + fin.format(DATE);
    }
}
