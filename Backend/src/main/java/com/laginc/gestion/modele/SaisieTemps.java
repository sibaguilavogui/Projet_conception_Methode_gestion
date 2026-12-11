package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Une ligne d'heures : tant d'heures sur telle tâche, tel jour (US-08). */
@Entity
@Table(name = "saisie_temps")
public class SaisieTemps {

    private static final DateTimeFormatter JOUR =
            DateTimeFormatter.ofPattern("EEE d MMM", Locale.FRENCH);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_saisie")
    private Long idSaisie;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_feuille")
    private FeuilleTemps feuille;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_tache")
    private Tache tache;

    @Column(name = "date_saisie", nullable = false)
    private LocalDate dateSaisie;

    @Column(name = "heures_travaillees", nullable = false, precision = 4, scale = 2)
    private BigDecimal heuresTravaillees;

    @Column(name = "commentaire", length = 255)
    private String commentaire;

    protected SaisieTemps() {
        // requis par JPA
    }

    public SaisieTemps(FeuilleTemps feuille, Tache tache, LocalDate dateSaisie,
                       BigDecimal heuresTravaillees, String commentaire) {
        this.feuille = feuille;
        this.tache = tache;
        this.dateSaisie = dateSaisie;
        this.heuresTravaillees = heuresTravaillees;
        this.commentaire = commentaire;
    }

    /** Libellé du jour, pour l'affichage : « lun. 23 nov. ». */
    public String getLibelleJour() {
        return dateSaisie.format(JOUR);
    }

    /**
     * Corrige la ligne sans toucher à sa tâche ni à son jour : après un rejet,
     * l'employé rectifie ce qu'il a déclaré, il ne ressaisit pas tout.
     */
    public void modifier(BigDecimal heures, String commentaire) {
        this.heuresTravaillees = heures;
        this.commentaire = commentaire == null ? "" : commentaire;
    }

    public Long getIdSaisie() {
        return idSaisie;
    }

    public FeuilleTemps getFeuille() {
        return feuille;
    }

    public void setFeuille(FeuilleTemps feuille) {
        this.feuille = feuille;
    }

    public Tache getTache() {
        return tache;
    }

    public void setTache(Tache tache) {
        this.tache = tache;
    }

    public LocalDate getDateSaisie() {
        return dateSaisie;
    }

    public void setDateSaisie(LocalDate dateSaisie) {
        this.dateSaisie = dateSaisie;
    }

    public BigDecimal getHeuresTravaillees() {
        return heuresTravaillees;
    }

    public void setHeuresTravaillees(BigDecimal heuresTravaillees) {
        this.heuresTravaillees = heuresTravaillees;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public void setCommentaire(String commentaire) {
        this.commentaire = commentaire;
    }
}