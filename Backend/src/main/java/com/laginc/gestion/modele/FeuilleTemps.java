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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Feuille de temps hebdomadaire d'un employé (US-08, US-17).
 * Une seule feuille par semaine, qui peut couvrir plusieurs projets ;
 * chaque projet est approuvé séparément par son propre gestionnaire.
 */
@Entity
@Table(name = "feuille_temps")
public class FeuilleTemps {

    /** US-08 : un employé ne peut pas déclarer plus de 16 h sur une même journée. */
    public static final BigDecimal MAXIMUM_PAR_JOUR = new BigDecimal("16");

    private static final DateTimeFormatter JOUR =
            DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_feuille")
    private Long idFeuille;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_employe")
    private Utilisateur employe;

    @Column(name = "semaine_debut", nullable = false)
    private LocalDate semaineDebut;

    @Column(name = "semaine_fin", nullable = false)
    private LocalDate semaineFin;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_feuille", nullable = false)
    private StatutFeuille statutFeuille = StatutFeuille.BROUILLON;

    @Column(name = "date_soumission")
    private LocalDateTime dateSoumission;

    @OneToMany(mappedBy = "feuille", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateSaisie ASC, idSaisie ASC")
    private List<SaisieTemps> saisies = new ArrayList<>();

    @OneToMany(mappedBy = "feuille", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<ApprobationProjet> approbations = new ArrayList<>();

    protected FeuilleTemps() {
        // requis par JPA
    }

    public FeuilleTemps(Utilisateur employe, LocalDate semaineDebut, LocalDate semaineFin) {
        this.employe = employe;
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

    public BigDecimal getTotalHeures() {
        BigDecimal total = BigDecimal.ZERO;
        for (SaisieTemps saisie : saisies) {
            total = total.add(saisie.getHeuresTravaillees());
        }
        return total;
    }

    public BigDecimal getHeuresDuJour(LocalDate jour) {
        BigDecimal total = BigDecimal.ZERO;
        for (SaisieTemps saisie : saisies) {
            if (saisie.getDateSaisie().equals(jour)) {
                total = total.add(saisie.getHeuresTravaillees());
            }
        }
        return total;
    }

    /** Les projets touchés par cette feuille, sans doublon. */
    public List<Projet> getProjets() {
        Map<Long, Projet> uniques = new LinkedHashMap<>();
        for (SaisieTemps saisie : saisies) {
            Projet p = saisie.getTache().getProjet();
            uniques.putIfAbsent(p.getIdProjet(), p);
        }
        return new ArrayList<>(uniques.values());
    }

    /** Les lignes de la feuille qui relèvent d'un projet donné. */
    public List<SaisieTemps> getSaisiesDuProjet(Long idProjet) {
        return saisies.stream()
                .filter(s -> s.getTache().getProjet().getIdProjet().equals(idProjet))
                .toList();
    }

    public BigDecimal getTotalHeuresProjet(Long idProjet) {
        BigDecimal total = BigDecimal.ZERO;
        for (SaisieTemps saisie : getSaisiesDuProjet(idProjet)) {
            total = total.add(saisie.getHeuresTravaillees());
        }
        return total;
    }

    /** US-17 : les refus à corriger, un par projet refusé. */
    public List<ApprobationProjet> getRejets() {
        return approbations.stream().filter(ApprobationProjet::isRejetee).toList();
    }

    /** La décision prise sur ce projet dans cette feuille, s'il y en a une. */
    public ApprobationProjet approbationDuProjet(Long idProjet) {
        return approbations.stream()
                .filter(a -> a.getProjet().getIdProjet().equals(idProjet))
                .findFirst()
                .orElse(null);
    }

    /**
     * US-17 et ENF-12 : dès qu'un projet est parti chez son gestionnaire, ses
     * heures ne bougent plus. Approuvées, c'est définitif ; en attente de
     * décision, on ne corrige pas sous les yeux de celui qui examine.
     *
     * Seul un projet rejeté rouvre, et lui seul : le rejet d'un projet ne rend
     * pas les autres projets de la même semaine modifiables.
     */
    public boolean projetVerrouille(Long idProjet) {
        ApprobationProjet decision = approbationDuProjet(idProjet);
        return decision != null && !decision.isRejetee();
    }

    /** Même question, pour une ligne précise : pratique à l'affichage. */
    public boolean saisieVerrouillee(SaisieTemps saisie) {
        return projetVerrouille(saisie.getTache().getProjet().getIdProjet());
    }

    /** Les lignes encore modifiables, celles dont le projet n'est pas figé. */
    public boolean aDesLignesModifiables() {
        return saisies.stream().anyMatch(s -> !saisieVerrouillee(s));
    }

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(semaineDebut) && !jour.isAfter(semaineFin);
    }

    public String getLibellePeriode() {
        return "Du " + semaineDebut.format(JOUR) + " au " + semaineFin.format(JOUR);
    }

    // ------------------------------------------------------------ accesseurs

    public Long getIdFeuille() { return idFeuille; }
    public Utilisateur getEmploye() { return employe; }
    public void setEmploye(Utilisateur employe) { this.employe = employe; }
    public LocalDate getSemaineDebut() { return semaineDebut; }
    public void setSemaineDebut(LocalDate semaineDebut) { this.semaineDebut = semaineDebut; }
    public LocalDate getSemaineFin() { return semaineFin; }
    public void setSemaineFin(LocalDate semaineFin) { this.semaineFin = semaineFin; }
    public StatutFeuille getStatutFeuille() { return statutFeuille; }
    public void setStatutFeuille(StatutFeuille statutFeuille) { this.statutFeuille = statutFeuille; }
    public LocalDateTime getDateSoumission() { return dateSoumission; }
    public void setDateSoumission(LocalDateTime dateSoumission) { this.dateSoumission = dateSoumission; }
    public List<SaisieTemps> getSaisies() { return saisies; }
    public List<ApprobationProjet> getApprobations() { return approbations; }
}