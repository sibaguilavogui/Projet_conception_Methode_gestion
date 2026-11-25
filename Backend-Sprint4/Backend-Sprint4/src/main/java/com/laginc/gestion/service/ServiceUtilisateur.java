package com.laginc.gestion.service;

import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Administrateur;
import com.laginc.gestion.modele.Employe;
import com.laginc.gestion.modele.GestionnaireProjet;
import com.laginc.gestion.modele.Role;
import com.laginc.gestion.modele.StatutCompte;
import com.laginc.gestion.modele.Utilisateur;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de gestion des comptes. Toutes les vérifications sont faites ici, côté serveur :
 * même si quelqu'un contourne les contrôles du navigateur, rien d'invalide n'entre dans la base.
 *
 * Deux chemins mènent à un compte :
 *   - l'inscription libre : la personne s'inscrit, le compte reste EN_ATTENTE ;
 *   - la création par l'administrateur (US-19) : le compte est ACTIF tout de suite.
 */
@Service
public class ServiceUtilisateur {

    private static final Pattern FORMAT_COURRIEL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MOT_DE_PASSE_MIN = 8;
    /** Toutes les adresses de l'entreprise se terminent ainsi. */
    public static final String DOMAINE_LAGINC = "@laginc.com";

    private final UtilisateurDepot depot;
    private final PasswordEncoder encodeur;

    public ServiceUtilisateur(UtilisateurDepot depot, PasswordEncoder encodeur) {
        this.depot = depot;
        this.encodeur = encodeur;
    }

    // ------------------------------------------------------------------ lecture

    /** Liste filtrée par texte (nom ou courriel), par rôle et par statut. */
    @Transactional(readOnly = true)
    public List<Utilisateur> lister(String recherche, String role, String statut) {
        String q = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return depot.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(u -> q.isEmpty()
                        || u.getNomComplet().toLowerCase(Locale.ROOT).contains(q)
                        || u.getCourriel().toLowerCase(Locale.ROOT).contains(q))
                .filter(u -> role == null || role.isBlank() || u.getCodeRole().equals(role))
                .filter(u -> statut == null || statut.isBlank() || u.getStatutCompte().name().equals(statut))
                .toList();
    }

    @Transactional(readOnly = true)
    public Utilisateur trouver(Long id) {
        return depot.findById(id).orElseThrow(() -> new RegleException("Cet utilisateur n'existe pas."));
    }

    @Transactional(readOnly = true)
    public long nombreTotal() { return depot.count(); }

    @Transactional(readOnly = true)
    public long nombreParStatut(StatutCompte statut) { return depot.countByStatutCompte(statut); }

    @Transactional(readOnly = true)
    public long nombreParRole(String code) { return depot.compterParRole(idRole(code)); }

    // ------------------------------------------------------------------ inscription libre

    /**
     * Inscription par la personne elle-même.
     * Le compte part en EN_ATTENTE avec le rôle le moins privilégié (Employé) :
     * c'est l'administrateur qui attribuera le rôle définitif en activant le compte.
     */
    @Transactional
    public Utilisateur inscrire(FormulaireInscription f) {
        validerIdentite(f.getPrenom(), f.getNom(), f.getCourriel(), null);

        if (vide(f.getMotDePasse()) || f.getMotDePasse().length() < MOT_DE_PASSE_MIN) {
            throw new RegleException("Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
        }
        if (!f.getMotDePasse().equals(f.getConfirmation())) {
            throw new RegleException("Les deux mots de passe ne sont pas identiques.");
        }

        Employe u = new Employe();
        u.setPrenom(f.getPrenom().trim());
        u.setNom(f.getNom().trim());
        u.setCourriel(f.getCourriel().trim().toLowerCase(Locale.ROOT));
        u.setMotDePasseHash(encodeur.encode(f.getMotDePasse()));
        u.setStatutCompte(StatutCompte.EN_ATTENTE);

        try {
            return depot.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
    }

    // ------------------------------------------------------------------ administration (US-19)

    /** Création par l'administrateur : le compte est actif immédiatement. */
    @Transactional
    public Utilisateur creer(FormulaireUtilisateur f) {
        validerIdentite(f.getPrenom(), f.getNom(), f.getCourriel(), null);
        idRole(f.getRole());

        if (vide(f.getMotDePasse()) || f.getMotDePasse().length() < MOT_DE_PASSE_MIN) {
            throw new RegleException("Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
        }
        Utilisateur u = nouvelUtilisateur(f.getRole());
        remplir(u, f);
        u.setMotDePasseHash(encodeur.encode(f.getMotDePasse()));
        u.setStatutCompte(StatutCompte.ACTIF);
        try {
            return depot.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
    }

    /** Modification : nom, courriel, rôle et, si rempli, le mot de passe. */
    @Transactional
    public void modifier(Long id, FormulaireUtilisateur f, Long idConnecte) {
        Utilisateur u = trouver(id);
        validerIdentite(f.getPrenom(), f.getNom(), f.getCourriel(), id);
        idRole(f.getRole());

        if (id.equals(idConnecte) && !u.getCodeRole().equals(f.getRole())) {
            throw new RegleException("Vous ne pouvez pas changer votre propre rôle.");
        }
        if (!vide(f.getMotDePasse())) {
            if (f.getMotDePasse().length() < MOT_DE_PASSE_MIN) {
                throw new RegleException("Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
            }
            u.setMotDePasseHash(encodeur.encode(f.getMotDePasse()));
        }
        boolean roleChange = !u.getCodeRole().equals(f.getRole());
        remplir(u, f);
        try {
            depot.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
        if (roleChange) {
            depot.changerRole(id, idRole(f.getRole()));
        }
    }

    /**
     * Approbation d'une demande : l'administrateur attribue le rôle définitif
     * et ouvre l'accès. C'est le seul endroit où un compte devient actif.
     */
    @Transactional
    public Utilisateur activer(Long id, String role, Long idConnecte) {
        Utilisateur u = trouver(id);
        idRole(role);

        if (id.equals(idConnecte) && !u.getCodeRole().equals(role)) {
            throw new RegleException("Vous ne pouvez pas changer votre propre rôle.");
        }
        boolean roleChange = !u.getCodeRole().equals(role);
        u.setStatutCompte(StatutCompte.ACTIF);
        depot.saveAndFlush(u);

        if (roleChange) {
            depot.changerRole(id, idRole(role));
        }
        return trouver(id);
    }

    /** Activer, désactiver ou remettre en attente un compte. */
    @Transactional
    public void changerStatut(Long id, StatutCompte statut, Long idConnecte) {
        if (statut != StatutCompte.ACTIF && id.equals(idConnecte)) {
            throw new RegleException("Vous ne pouvez pas retirer l'accès à votre propre compte.");
        }
        Utilisateur u = trouver(id);
        u.setStatutCompte(statut);
        depot.save(u);
    }

    /** Crée le premier administrateur si la base n'en contient aucun. */
    @Transactional
    public boolean creerAdministrateurInitial(String courriel, String motDePasse) {
        if (depot.compterParRole(Role.ID_ADMIN) > 0) {
            return false;
        }
        Administrateur a = new Administrateur();
        a.setPrenom("Admin");
        a.setNom("LAG");
        a.setCourriel(courriel);
        a.setMotDePasseHash(encodeur.encode(motDePasse));
        a.setStatutCompte(StatutCompte.ACTIF);
        depot.save(a);
        return true;
    }

    // ------------------------------------------------------------------ outils

    private void validerIdentite(String prenom, String nom, String courriel, Long idModifie) {
        if (vide(prenom) || vide(nom)) {
            throw new RegleException("Le prénom et le nom sont obligatoires.");
        }
        if (prenom.trim().length() > 50 || nom.trim().length() > 50) {
            throw new RegleException("Le prénom et le nom ne doivent pas dépasser 50 caractères.");
        }
        if (vide(courriel) || !FORMAT_COURRIEL.matcher(courriel.trim()).matches()) {
            throw new RegleException("Le courriel n'est pas valide.");
        }
        if (courriel.trim().length() > 100) {
            throw new RegleException("Le courriel ne doit pas dépasser 100 caractères.");
        }
        String adresse = courriel.trim();
        if (!adresse.toLowerCase(Locale.ROOT).endsWith(DOMAINE_LAGINC)) {
            throw new RegleException("Le courriel doit être une adresse de LAG Inc. et se terminer par " + DOMAINE_LAGINC + ".");
        }
        boolean doublon = idModifie == null
                ? depot.existsByCourrielIgnoreCase(adresse)
                : depot.existsByCourrielIgnoreCaseAndIdUtilisateurNot(adresse, idModifie);
        if (doublon) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
    }

    private void remplir(Utilisateur u, FormulaireUtilisateur f) {
        u.setPrenom(f.getPrenom().trim());
        u.setNom(f.getNom().trim());
        u.setCourriel(f.getCourriel().trim().toLowerCase(Locale.ROOT));
    }

    /** Fabrique : crée la bonne sous-classe selon le rôle choisi. */
    private Utilisateur nouvelUtilisateur(String role) {
        return switch (idRole(role)) {
            case Role.ID_ADMIN -> new Administrateur();
            case Role.ID_GESTIONNAIRE -> new GestionnaireProjet();
            default -> new Employe();
        };
    }

    private int idRole(String code) {
        if (code == null) {
            throw new RegleException("Le rôle est obligatoire.");
        }
        return switch (code) {
            case "ADMIN" -> Role.ID_ADMIN;
            case "GESTIONNAIRE" -> Role.ID_GESTIONNAIRE;
            case "EMPLOYE" -> Role.ID_EMPLOYE;
            default -> throw new RegleException("Le rôle est obligatoire.");
        };
    }

    private static boolean vide(String s) {
        return s == null || s.isBlank();
    }
}