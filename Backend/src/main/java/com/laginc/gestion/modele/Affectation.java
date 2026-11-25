package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDate;

/**
 * Lien entre un employé et une tâche (table AFFECTATION, US-03).
 * Un employé peut être affecté à plusieurs tâches.
 */
@Entity
@Table(name = "affectation")
public class Affectation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_affectation")
    private Long idAffectation;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_tache", nullable = false)
    private Tache tache;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_utilisateur", nullable = false)
    private Utilisateur employe;

    @Column(name = "date_affectation")
    private LocalDate dateAffectation = LocalDate.now();

    public Affectation() {
    }

    public Affectation(Tache tache, Utilisateur employe) {
        this.tache = tache;
        this.employe = employe;
    }

    public Long getIdAffectation() { return idAffectation; }
    public Tache getTache() { return tache; }
    public void setTache(Tache tache) { this.tache = tache; }
    public Utilisateur getEmploye() { return employe; }
    public void setEmploye(Utilisateur employe) { this.employe = employe; }
    public LocalDate getDateAffectation() { return dateAffectation; }
    public void setDateAffectation(LocalDate dateAffectation) { this.dateAffectation = dateAffectation; }
}