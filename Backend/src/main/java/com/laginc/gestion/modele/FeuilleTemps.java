package com.laginc.gestion.modele;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Feuille de temps d'un employé, pour un projet et une semaine (US-08, US-17).
 * L'unicité (employé, projet, semaine) est garantie par la contrainte uq_feuille.
 */
@Entity
@Table(name = "feuille_temps")
public class FeuilleTemps {

    /** US-08 : un employé ne peut pas déclarer plus de 16 h sur une même journée. */
    public static final BigDecimal MAXIMUM_PAR_JOUR = new BigDecimal("16");

    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("d MMM yyyy");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_feuille")
    private Long idFeuille;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_employe")
    private Utilisateur employe;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_projet")
    private Projet projet;

    @Column(name = "semaine_debut", nullable = false)
    private LocalDate semaineDebut;

    @Column(name = "semaine_fin", nullable = false)
    private LocalDate semaineFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_feuille", nullable = false)
    private StatutFeuille statutFeuille = StatutFeuille.BROUILLON;

    @Column(name = "date_soumission")
    private LocalDateTime dateSoumission;

    @ManyToOne
    @JoinColumn(name = "id_approbateur")
    private Utilisateur approbateur;

    @Column(name = "date_approbation")
    private LocalDateTime dateApprobation;

    @Column(name = "commentaire_rejet", length = 255)
    private String commentaireRejet;

    @OneToMany(mappedBy = "feuille", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateSaisie ASC, idSaisie ASC")
    private List<SaisieTemps> saisies = new ArrayList<>();

    protected FeuilleTemps() {
        // requis par JPA
    }

    public FeuilleTemps(Utilisateur employe, Projet projet, LocalDate semaineDebut, LocalDate semaineFin) {
        this.employe = employe;
        this.projet = projet;
        this.semaineDebut = semaineDebut;
        this.semaineFin = semaineFin;
    }

    // ------------------------------------------------------------ règles

    /** Tant qu'elle n'est pas soumise ou approuvée, l'employé peut la retoucher. */
    public boolean estModifiable() {
        return statutFeuille == StatutFeuille.BROUILLON || statutFeuille == StatutFeuille.REJETEE;
    }

    public boolean isSoumise() {
        return statutFeuille == StatutFeuille.SOUMISE;
    }

    public boolean isApprouvee() {
        return statutFeuille == StatutFeuille.APPROUVEE;
    }

    public boolean isRejetee() {
        return statutFeuille == StatutFeuille.REJETEE;
    }

    /** Total de la semaine, pour ce projet seulement. */
    public BigDecimal getTotalHeures() {
        BigDecimal total = BigDecimal.ZERO;
        for (SaisieTemps saisie : saisies) {
            total = total.add(saisie.getHeuresTravaillees());
        }
        return total;
    }

    /** Heures déclarées ce jour-là sur ce projet. */
    public BigDecimal getHeuresDuJour(LocalDate jour) {
        BigDecimal total = BigDecimal.ZERO;
        for (SaisieTemps saisie : saisies) {
            if (saisie.getDateSaisie().equals(jour)) {
                total = total.add(saisie.getHeuresTravaillees());
            }
        }
        return total;
    }

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(semaineDebut) && !jour.isAfter(semaineFin);
    }

    public String getLibellePeriode() {
        return "Du " + semaineDebut.format(JOUR) + " au " + semaineFin.format(JOUR);
    }

    // ------------------------------------------------------------ accesseurs

    public Long getIdFeuille() {
        return idFeuille;
    }

    public Utilisateur getEmploye() {
        return employe;
    }

    public void setEmploye(Utilisateur employe) {
        this.employe = employe;
    }

    public Projet getProjet() {
        return projet;
    }

    public void setProjet(Projet projet) {
        this.projet = projet;
    }

    public LocalDate getSemaineDebut() {
        return semaineDebut;
    }

    public void setSemaineDebut(LocalDate semaineDebut) {
        this.semaineDebut = semaineDebut;
    }

    public LocalDate getSemaineFin() {
        return semaineFin;
    }

    public void setSemaineFin(LocalDate semaineFin) {
        this.semaineFin = semaineFin;
    }

    public StatutFeuille getStatutFeuille() {
        return statutFeuille;
    }

    public void setStatutFeuille(StatutFeuille statutFeuille) {
        this.statutFeuille = statutFeuille;
    }

    public String getCommentaireRejet() {
        return commentaireRejet;
    }

    public void setCommentaireRejet(String commentaireRejet) {
        this.commentaireRejet = commentaireRejet;
    }

    public LocalDateTime getDateSoumission() {
        return dateSoumission;
    }

    public void setDateSoumission(LocalDateTime dateSoumission) {
        this.dateSoumission = dateSoumission;
    }

    public Utilisateur getApprobateur() {
        return approbateur;
    }

    public void setApprobateur(Utilisateur approbateur) {
        this.approbateur = approbateur;
    }

    public LocalDateTime getDateApprobation() {
        return dateApprobation;
    }

    public void setDateApprobation(LocalDateTime dateApprobation) {
        this.dateApprobation = dateApprobation;
    }

    public List<SaisieTemps> getSaisies() {
        return saisies;
    }
}