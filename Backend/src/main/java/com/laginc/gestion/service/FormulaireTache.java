package com.laginc.gestion.service;

import java.util.ArrayList;
import java.util.List;

/** Champs du formulaire « Nouvelle tâche ou sous-tâche ». */
public class FormulaireTache {

    private String idProjet;
    private String idParente;
    private String nom;
    private String description;
    private String heuresEstimees;
    private String statut;
    private List<Long> employes = new ArrayList<>();

    public String getIdProjet() { return idProjet; }
    public void setIdProjet(String idProjet) { this.idProjet = idProjet; }
    public String getIdParente() { return idParente; }
    public void setIdParente(String idParente) { this.idParente = idParente; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getHeuresEstimees() { return heuresEstimees; }
    public void setHeuresEstimees(String heuresEstimees) { this.heuresEstimees = heuresEstimees; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
    public List<Long> getEmployes() { return employes; }
    public void setEmployes(List<Long> employes) { this.employes = employes; }
}