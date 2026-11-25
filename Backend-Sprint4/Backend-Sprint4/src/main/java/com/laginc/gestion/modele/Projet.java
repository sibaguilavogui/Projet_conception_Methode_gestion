package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Projet de LAG Inc. (table PROJET).
 *
 * Le gestionnaire est typé Utilisateur et non GestionnaireProjet : l'administrateur
 * peut changer le rôle de quelqu'un, et on ne veut pas que la page des projets
 * devienne illisible pour autant. La règle « seul un gestionnaire peut être
 * responsable » est vérifiée dans ServiceProjet.
 */
@Entity
@Table(name = "projet")
public class Projet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_projet")
    private Long idProjet;

    @Column(name = "code_projet", nullable = false, unique = true, length = 20)
    private String codeProjet;

    @Column(name = "titre", nullable = false, length = 100)
    private String titre;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_projet", nullable = false, length = 20)
    private StatutProjet statutProjet = StatutProjet.EN_ATTENTE;

    @Column(name = "est_template", nullable = false)
    private boolean estTemplate = false;

    @Column(name = "heures_estimees_totales", precision = 8, scale = 2)
    private BigDecimal heuresEstimeesTotales;

    @Column(name = "date_debut")
    private LocalDate dateDebut;

    @Column(name = "date_echeance")
    private LocalDate dateEcheance;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_gestionnaire", nullable = false)
    private Utilisateur gestionnaire;

    // ---------------- règles d'affaires ----------------

    /** US-06 : un gestionnaire ne modifie que ses propres projets. */
    public boolean estGerePar(Long idUtilisateur) {
        return gestionnaire != null
                && idUtilisateur != null
                && idUtilisateur.equals(gestionnaire.getIdUtilisateur());
    }

    /** US-06 : la suppression d'un projet actif est refusée. */
    public boolean peutEtreSupprime() {
        return statutProjet != StatutProjet.ACTIF;
    }

    /** Projet dont l'échéance est passée alors qu'il n'est pas terminé. */
    public boolean isEnRetard() {
        return dateEcheance != null
                && statutProjet != StatutProjet.COMPLETE
                && LocalDate.now().isAfter(dateEcheance);
    }

    // ---------------- accesseurs ----------------

    public Long getIdProjet() { return idProjet; }
    public String getCodeProjet() { return codeProjet; }
    public void setCodeProjet(String codeProjet) { this.codeProjet = codeProjet; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public StatutProjet getStatutProjet() { return statutProjet; }
    public void setStatutProjet(StatutProjet statutProjet) { this.statutProjet = statutProjet; }
    public boolean isEstTemplate() { return estTemplate; }
    public void setEstTemplate(boolean estTemplate) { this.estTemplate = estTemplate; }
    public BigDecimal getHeuresEstimeesTotales() { return heuresEstimeesTotales; }
    public void setHeuresEstimeesTotales(BigDecimal h) { this.heuresEstimeesTotales = h; }
    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }
    public LocalDate getDateEcheance() { return dateEcheance; }
    public void setDateEcheance(LocalDate dateEcheance) { this.dateEcheance = dateEcheance; }
    public Utilisateur getGestionnaire() { return gestionnaire; }
    public void setGestionnaire(Utilisateur gestionnaire) { this.gestionnaire = gestionnaire; }
}