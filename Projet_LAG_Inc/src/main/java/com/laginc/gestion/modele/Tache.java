package com.laginc.gestion.modele;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * Tâche d'un projet (table TACHE).
 * La hiérarchie des sous-tâches est sans limite de niveau (US-02).
 */
@Entity
@Table(name = "tache")
public class Tache {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_tache")
    private Long idTache;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_projet", nullable = false)
    private Projet projet;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_tache_parente")
    private Tache tacheParente;

    @OneToMany(mappedBy = "tacheParente")
    private List<Tache> sousTaches = new ArrayList<>();

    @Column(name = "nom_tache", nullable = false, length = 100)
    private String nomTache;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "statut_tache", nullable = false, length = 20)
    private StatutTache statutTache = StatutTache.BACKLOG;
    @Column(name = "heures_estimees", precision = 6, scale = 2)
    private BigDecimal heuresEstimees = BigDecimal.ZERO;

    @OneToMany(mappedBy = "tache", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Affectation> affectations = new ArrayList<>();


    /** US-04 et US-08 : une tâche finie n'accepte plus de saisie d'heures. */
    public boolean isTerminee() {
        return statutTache == StatutTache.FINI;
    }

    public boolean isRacine() {
        return tacheParente == null;
    }

    /** Profondeur dans l'arbre, pour l'indentation. */
    public int getNiveau() {
        int niveau = 0;
        Tache parente = tacheParente;
        while (parente != null) {
            niveau++;
            parente = parente.getTacheParente();
        }
        return niveau;
    }

    /** Somme des enveloppes des sous-tâches directes. */
    public BigDecimal getHeuresSousTaches() {
        BigDecimal total = BigDecimal.ZERO;
        for (Tache sousTache : sousTaches) {
            BigDecimal h = sousTache.getHeuresEstimees();
            total = total.add(h == null ? BigDecimal.ZERO : h);
        }
        return total;
    }

    /** Heures de l'enveloppe qui ne sont pas encore confiées à une sous-tâche. */
    public BigDecimal getHeuresNonReparties() {
        BigDecimal propre = heuresEstimees == null ? BigDecimal.ZERO : heuresEstimees;
        return propre.subtract(getHeuresSousTaches());
    }

    /** Les sous-tâches réclament plus d'heures que l'enveloppe de la tâche. */
    public boolean isEnveloppeDepassee() {
        return getHeuresNonReparties().compareTo(BigDecimal.ZERO) < 0;
    }

    /** US-03 : vrai si cet employé est affecté à la tâche. */
    public boolean estAffecteA(Long idEmploye) {
        return affectations.stream()
                .anyMatch(a -> a.getEmploye() != null
                        && a.getEmploye().getIdUtilisateur().equals(idEmploye));
    }

    /** Vrai si la tâche n'a aucune sous-tâche. */
    public boolean isSansSousTaches() {
        return sousTaches.isEmpty();
    }

    /**
     * US-08 : saisie possible sur toute tâche assignée et non finie.
     * Une tâche parente en accepte aussi, pour sa part non répartie.
     */
    public boolean accepteSaisie(Long idEmploye) {
        return !isTerminee() && estAffecteA(idEmploye);
    }

    /** Noms des employés affectés, pour l'affichage. */
    public String getNomsAffectes() {
        if (affectations.isEmpty()) {
            return "—";
        }
        return affectations.stream()
                .map(a -> a.getEmploye().getNomComplet())
                .reduce((a, b) -> a + ", " + b)
                .orElse("—");
    }
    /** Identifiants des employés affectés, pour le filtrage côté formulaire. */
    public String getIdsAffectes() {
        StringBuilder ids = new StringBuilder();
        for (Affectation affectation : affectations) {
            if (ids.length() > 0) {
                ids.append(',');
            }
            ids.append(affectation.getEmploye().getIdUtilisateur());
        }
        return ids.toString();
    }


    public Long getIdTache() { return idTache; }
    public Projet getProjet() { return projet; }
    public void setProjet(Projet projet) { this.projet = projet; }
    public Tache getTacheParente() { return tacheParente; }
    public void setTacheParente(Tache tacheParente) { this.tacheParente = tacheParente; }
    public List<Tache> getSousTaches() { return sousTaches; }
    public String getNomTache() { return nomTache; }
    public void setNomTache(String nomTache) { this.nomTache = nomTache; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public StatutTache getStatutTache() { return statutTache; }
    public void setStatutTache(StatutTache statutTache) { this.statutTache = statutTache; }
    public BigDecimal getHeuresEstimees() { return heuresEstimees; }
    public void setHeuresEstimees(BigDecimal heuresEstimees) { this.heuresEstimees = heuresEstimees; }
    public List<Affectation> getAffectations() { return affectations; }
}