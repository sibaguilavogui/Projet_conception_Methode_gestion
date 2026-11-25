package com.laginc.gestion.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Une journée de la feuille, prête à afficher : libellés et heures déjà calculés. */
public class JourFeuille {

    private static final DateTimeFormatter COURT = DateTimeFormatter.ofPattern("EEE d", Locale.FRENCH);
    private static final DateTimeFormatter COMPLET = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.FRENCH);

    private final LocalDate date;
    private final String libelleCourt;
    private final String libelleComplet;
    private final BigDecimal heures;
    private final boolean sature;
    private final boolean aujourdhui;

    public JourFeuille(LocalDate date, BigDecimal heures, boolean sature, boolean aujourdhui) {
        this.date = date;
        this.libelleCourt = date.format(COURT);
        this.libelleComplet = date.format(COMPLET);
        this.heures = heures;
        this.sature = sature;
        this.aujourdhui = aujourdhui;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getLibelleCourt() {
        return libelleCourt;
    }

    public String getLibelleComplet() {
        return libelleComplet;
    }

    public BigDecimal getHeures() {
        return heures;
    }

    public boolean isSature() {
        return sature;
    }

    public boolean isAujourdhui() {
        return aujourdhui;
    }
}