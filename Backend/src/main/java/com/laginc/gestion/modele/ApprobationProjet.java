package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Décision d'un gestionnaire sur un projet présent dans une feuille de temps.
 * Une feuille couvrant trois projets porte trois lignes : chaque gestionnaire
 * ne tranche que la sienne (US-17).
 */
@Entity
@Table(name = "approbation_projet")
public class ApprobationProjet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_approbation")
    private Long idApprobation;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_feuille")
    private FeuilleTemps feuille;

    @ManyToOne(optional = false)
    @JoinColumn(name = "id_projet")
    private Projet projet;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_approbation", nullable = false)
    private StatutApprobation statutApprobation = StatutApprobation.SOUMISE;

    @ManyToOne
    @JoinColumn(name = "id_approbateur")
    private Utilisateur approbateur;

    @Column(name = "date_decision")
    private LocalDateTime dateDecision;

    @Column(name = "commentaire_rejet", length = 255)
    private String commentaireRejet;

    protected ApprobationProjet() {
        // requis par JPA
    }

    public ApprobationProjet(FeuilleTemps feuille, Projet projet) {
        this.feuille = feuille;
        this.projet = projet;
    }

    public boolean isEnAttente() {
        return statutApprobation == StatutApprobation.SOUMISE;
    }

    public boolean isApprouvee() {
        return statutApprobation == StatutApprobation.APPROUVEE;
    }

    public boolean isRejetee() {
        return statutApprobation == StatutApprobation.REJETEE;
    }

    /** Heures de la feuille qui relèvent de ce projet. */
    public java.math.BigDecimal getTotalHeures() {
        return feuille.getTotalHeuresProjet(projet.getIdProjet());
    }

    public Long getIdApprobation() { return idApprobation; }
    public FeuilleTemps getFeuille() { return feuille; }
    public void setFeuille(FeuilleTemps feuille) { this.feuille = feuille; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public StatutApprobation getStatutApprobation() { return statutApprobation; }
    public void setStatutApprobation(StatutApprobation s) { this.statutApprobation = s; }
    public Utilisateur getApprobateur() { return approbateur; }
    public void setApprobateur(Utilisateur approbateur) { this.approbateur = approbateur; }
    public LocalDateTime getDateDecision() { return dateDecision; }
    public void setDateDecision(LocalDateTime dateDecision) { this.dateDecision = dateDecision; }
    public String getCommentaireRejet() { return commentaireRejet; }
    public void setCommentaireRejet(String commentaireRejet) { this.commentaireRejet = commentaireRejet; }
}