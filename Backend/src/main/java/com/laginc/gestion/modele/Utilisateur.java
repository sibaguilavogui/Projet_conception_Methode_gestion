package com.laginc.gestion.modele;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Classe mère abstraite de tous les utilisateurs (diagramme de classes).
 *
 * Héritage : une seule table UTILISATEUR (SINGLE_TABLE). La colonne id_role
 * indique quelle sous-classe créer : 1 = Administrateur, 2 = GestionnaireProjet, 3 = Employe.
 *
 * Polymorphisme : chaque sous-classe donne sa propre réponse aux méthodes
 * abstraites (code du rôle, page d'accueil, etc.).
 */
@Entity
@Table(name = "utilisateur")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "id_role", discriminatorType = DiscriminatorType.INTEGER)
public abstract class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_utilisateur")
    private Long idUtilisateur;

    @Column(name = "nom", nullable = false, length = 50)
    private String nom;

    @Column(name = "prenom", nullable = false, length = 50)
    private String prenom;

    @Column(name = "courriel", nullable = false, unique = true, length = 100)
    private String courriel;

    @Column(name = "mot_de_passe_hash", nullable = false)
    private String motDePasseHash;

    /** Remplace l'ancien est_actif : trois états au lieu de deux. */
    @Enumerated(EnumType.STRING)
    @Column(name = "statut_compte", nullable = false, length = 20)
    private StatutCompte statutCompte = StatutCompte.EN_ATTENTE;



    /** Association « possède » vers ROLE (lecture seule : la colonne sert aussi au discriminant). */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "id_role", insertable = false, updatable = false)
    private Role role;

    // ---------------- méthodes polymorphes ----------------

    /** Code du rôle : ADMIN, GESTIONNAIRE ou EMPLOYE. */
    public abstract String getCodeRole();

    /** Libellé affiché à l'écran. */
    public abstract String getLibelleRole();

    /** Page affichée juste après la connexion. */
    public abstract String getPageAccueil();

    /** Classe CSS du badge de rôle (voir app.css). */
    public abstract String getRoleCss();

    /**
     * US-05 et US-06 : cet utilisateur a-t-il le droit de toucher à ce projet ?
     * Chaque rôle répond pour lui-même : c'est ici que vit le contrôle d'accès,
     * et non dans une comparaison de chaînes éparpillée dans les services.
     */
    public abstract boolean peutModifier(Projet projet);

    /** US-17 : cette feuille de temps relève-t-elle de cet utilisateur ? */
    public abstract boolean peutApprouver(FeuilleTemps feuille);

    // ---------------- méthodes communes ----------------

    public String getNomComplet() {
        return prenom + " " + nom;
    }

    public String getInitiales() {
        String p = (prenom == null || prenom.isBlank()) ? "" : prenom.substring(0, 1);
        String n = (nom == null || nom.isBlank()) ? "" : nom.substring(0, 1);
        return (p + n).toUpperCase();
    }

    /** Seul un compte approuvé peut se connecter. */
    public boolean peutSeConnecter() {
        return statutCompte == StatutCompte.ACTIF;
    }

    public boolean isEnAttente()  { return statutCompte == StatutCompte.EN_ATTENTE; }
    public boolean isActif()      { return statutCompte == StatutCompte.ACTIF; }
    public boolean isDesactive()  { return statutCompte == StatutCompte.DESACTIVE; }

    // ---------------- accesseurs ----------------

    public Long getIdUtilisateur() { return idUtilisateur; }
    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }
    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }
    public String getCourriel() { return courriel; }
    public void setCourriel(String courriel) { this.courriel = courriel; }
    public String getMotDePasseHash() { return motDePasseHash; }
    public void setMotDePasseHash(String motDePasseHash) { this.motDePasseHash = motDePasseHash; }
    public StatutCompte getStatutCompte() { return statutCompte; }
    public void setStatutCompte(StatutCompte statutCompte) { this.statutCompte = statutCompte;}
    public Role getRole() { return role; }
}