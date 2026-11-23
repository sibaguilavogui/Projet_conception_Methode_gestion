package com.laginc.gestion.service;

import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Administrateur;
import com.laginc.gestion.modele.Employe;
import com.laginc.gestion.modele.GestionnaireProjet;
import com.laginc.gestion.modele.Role;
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
 */
@Service
public class ServiceUtilisateur {

    private static final Pattern FORMAT_COURRIEL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int MOT_DE_PASSE_MIN = 8;

    private final UtilisateurDepot depot;
    private final PasswordEncoder encodeur;

    public ServiceUtilisateur(UtilisateurDepot depot, PasswordEncoder encodeur) {
        this.depot = depot;
        this.encodeur = encodeur;
    }

    // ------------------------------------------------------------------ lecture

    /** Liste filtrée par texte (nom ou courriel) et par rôle. */
    @Transactional(readOnly = true)
    public List<Utilisateur> lister(String recherche, String role) {
        String q = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return depot.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(u -> q.isEmpty()
                        || u.getNomComplet().toLowerCase(Locale.ROOT).contains(q)
                        || u.getCourriel().toLowerCase(Locale.ROOT).contains(q))
                .filter(u -> role == null || role.isBlank() || u.getCodeRole().equals(role))
                .toList();
    }

    @Transactional(readOnly = true)
    public Utilisateur trouver(Long id) {
        return depot.findById(id).orElseThrow(() -> new RegleException("Cet utilisateur n'existe pas."));
    }

    @Transactional(readOnly = true)
    public long nombreTotal() { return depot.count(); }

    @Transactional(readOnly = true)
    public long nombreActifs() { return depot.countByEstActifTrue(); }

    @Transactional(readOnly = true)
    public long nombreParRole(String code) { return depot.compterParRole(idRole(code)); }

    // ------------------------------------------------------------------ écriture

    /** Création d'un compte (sprint 3, point 2). */
    @Transactional
    public Utilisateur creer(FormulaireUtilisateur f) {
        valider(f, null);
        if (vide(f.getMotDePasse()) || f.getMotDePasse().length() < MOT_DE_PASSE_MIN) {
            throw new RegleException("Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
        }
        Utilisateur u = nouvelUtilisateur(f.getRole());
        remplir(u, f);
        u.setMotDePasseHash(encodeur.encode(f.getMotDePasse()));
        u.setEstActif(true);
        try {
            return depot.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            // filet de sécurité : la contrainte UNIQUE de la base refuse aussi les doublons
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
    }

    /** Modification : nom, courriel, rôle et, si rempli, le mot de passe. */
    @Transactional
    public void modifier(Long id, FormulaireUtilisateur f, Long idConnecte) {
        Utilisateur u = trouver(id);
        valider(f, id);
        if (id.equals(idConnecte) && !u.getCodeRole().equals(f.getRole())) {
            throw new RegleException("Vous ne pouvez pas changer votre propre rôle.");
        }
        if (!vide(f.getMotDePasse())) {
            if (f.getMotDePasse().length() < MOT_DE_PASSE_MIN) {
                throw new RegleException("Le mot de passe doit contenir au moins " + MOT_DE_PASSE_MIN + " caractères.");
            }
            u.setMotDePasseHash(encodeur.encode(f.getMotDePasse()));
        }
        remplir(u, f);
        try {
            depot.saveAndFlush(u);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
        if (!u.getCodeRole().equals(f.getRole())) {
            depot.changerRole(id, idRole(f.getRole()));
        }
    }

    /** Activer ou désactiver un compte (un compte désactivé ne peut plus se connecter). */
    @Transactional
    public void changerActif(Long id, boolean actif, Long idConnecte) {
        if (!actif && id.equals(idConnecte)) {
            throw new RegleException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        Utilisateur u = trouver(id);
        u.setEstActif(actif);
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
        a.setEstActif(true);
        depot.save(a);
        return true;
    }

    // ------------------------------------------------------------------ outils

    private void valider(FormulaireUtilisateur f, Long idModifie) {
        if (vide(f.getPrenom()) || vide(f.getNom())) {
            throw new RegleException("Le prénom et le nom sont obligatoires.");
        }
        if (f.getPrenom().trim().length() > 50 || f.getNom().trim().length() > 50) {
            throw new RegleException("Le prénom et le nom ne doivent pas dépasser 50 caractères.");
        }
        if (vide(f.getCourriel()) || !FORMAT_COURRIEL.matcher(f.getCourriel().trim()).matches()) {
            throw new RegleException("Le courriel n'est pas valide.");
        }
        if (f.getCourriel().trim().length() > 100) {
            throw new RegleException("Le courriel ne doit pas dépasser 100 caractères.");
        }
        String courriel = f.getCourriel().trim();
        boolean doublon = idModifie == null
                ? depot.existsByCourrielIgnoreCase(courriel)
                : depot.existsByCourrielIgnoreCaseAndIdUtilisateurNot(courriel, idModifie);
        if (doublon) {
            throw new RegleException("Ce courriel est déjà utilisé par un autre compte.");
        }
        idRole(f.getRole()); // lève une erreur si le rôle est absent ou inconnu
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
