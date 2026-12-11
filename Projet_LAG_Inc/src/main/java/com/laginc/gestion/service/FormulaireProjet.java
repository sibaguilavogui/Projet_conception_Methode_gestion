package com.laginc.gestion.service;

/**
 * Champs du formulaire « Créer / Modifier un projet ».
 * Tout arrive sous forme de texte : la conversion et les messages d'erreur
 * sont faits dans ServiceProjet, côté serveur.
 */
public class FormulaireProjet {

    private String code;
    private String titre;
    private String description;
    private String budgetHeures;
    private String dateDebut;
    private String dateEcheance;
    private String statut;
    private boolean estTemplate;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getBudgetHeures() { return budgetHeures; }
    public void setBudgetHeures(String budgetHeures) { this.budgetHeures = budgetHeures; }
    public String getDateDebut() { return dateDebut; }
    public void setDateDebut(String dateDebut) { this.dateDebut = dateDebut; }
    public String getDateEcheance() { return dateEcheance; }
    public void setDateEcheance(String dateEcheance) { this.dateEcheance = dateEcheance; }
    public String getStatut() { return statut; }
    public void setStatut(String statut) { this.statut = statut; }
    public boolean isEstTemplate() { return estTemplate; }
    public void setEstTemplate(boolean estTemplate) { this.estTemplate = estTemplate; }
}