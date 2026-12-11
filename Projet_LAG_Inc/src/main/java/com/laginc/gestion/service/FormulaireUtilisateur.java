package com.laginc.gestion.service;

/** Champs envoyés par la fenêtre « Ajouter / Modifier un utilisateur ». */
public class FormulaireUtilisateur {

    private String prenom;
    private String nom;
    private String courriel;
    private String role;
    private String motDePasse;

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getCourriel() { return courriel; }
    public void setCourriel(String courriel) { this.courriel = courriel; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public String getMotDePasse() { return motDePasse; }
    public void setMotDePasse(String motDePasse) { this.motDePasse = motDePasse; }
}
