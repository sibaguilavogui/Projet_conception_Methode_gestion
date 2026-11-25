package com.laginc.gestion.service;

import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de gestion des projets (US-01, US-05, US-06).
 * Toutes les vérifications sont faites ici, côté serveur.
 */
@Service
public class ServiceProjet {

    private final ProjetDepot depot;
    private final UtilisateurDepot utilisateurs;

    public ServiceProjet(ProjetDepot depot, UtilisateurDepot utilisateurs) {
        this.depot = depot;
        this.utilisateurs = utilisateurs;
    }

    // ------------------------------------------------------------------ lecture

    /** US-05 : tout le monde voit tous les projets ; seuls les siens sont modifiables. */
    @Transactional(readOnly = true)
    public List<Projet> lister(String recherche, String statut, boolean mesProjets, Long idConnecte) {
        String q = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return depot.findAllByOrderByCodeProjetAsc().stream()
                .filter(p -> !p.isEstTemplate())
                .filter(p -> q.isEmpty()
                        || p.getCodeProjet().toLowerCase(Locale.ROOT).contains(q)
                        || p.getTitre().toLowerCase(Locale.ROOT).contains(q))
                .filter(p -> statut == null || statut.isBlank() || p.getStatutProjet().name().equals(statut))
                .filter(p -> !mesProjets || p.estGerePar(idConnecte))
                .toList();
    }

    @Transactional(readOnly = true)
    public Projet trouver(Long id) {
        return depot.findById(id).orElseThrow(() -> new RegleException("Ce projet n'existe pas."));
    }

    @Transactional(readOnly = true)
    public long nombreParStatut(StatutProjet statut) { return depot.countByStatutProjet(statut); }

    @Transactional(readOnly = true)
    public long nombreDe(Long idGestionnaire) { return depot.countByGestionnaireIdUtilisateur(idGestionnaire); }
    /** Les projets dont cet utilisateur est responsable. */
    @Transactional(readOnly = true)
    public List<Projet> mesProjets(Long idGestionnaire) {
        return lister(null, null, true, idGestionnaire);
    }

    @Transactional(readOnly = true)
    public long compterMesProjets(Long idGestionnaire, StatutProjet statut) {
        return mesProjets(idGestionnaire).stream()
                .filter(p -> p.getStatutProjet() == statut)
                .count();
    }

    @Transactional(readOnly = true)
    public long compterMesProjetsEnRetard(Long idGestionnaire) {
        return mesProjets(idGestionnaire).stream()
                .filter(Projet::isEnRetard)
                .count();
    }

    // ------------------------------------------------------------------ écriture

    /** US-01 : le gestionnaire qui crée le projet en devient responsable. */
    @Transactional
    public Projet creer(FormulaireProjet f, Long idGestionnaire) {
        Utilisateur gestionnaire = utilisateurs.findById(idGestionnaire)
                .orElseThrow(() -> new RegleException("Gestionnaire introuvable."));
        if (!"GESTIONNAIRE".equals(gestionnaire.getCodeRole())) {
            throw new RegleException("Seul un gestionnaire de projet peut créer un projet.");
        }

        Projet p = new Projet();
        remplir(p, f, null);
        p.setGestionnaire(gestionnaire);

        try {
            return depot.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce code de projet est déjà utilisé.");
        }
    }

    /** US-06 : un gestionnaire ne modifie que ses propres projets. */
    @Transactional
    public Projet modifier(Long id, FormulaireProjet f, Long idConnecte) {
        Projet p = trouver(id);
        verifierProprietaire(p, idConnecte);
        remplir(p, f, id);
        try {
            return depot.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw new RegleException("Ce code de projet est déjà utilisé.");
        }
    }

    /** US-06 : la suppression d'un projet actif est refusée. */
    @Transactional
    public String supprimer(Long id, Long idConnecte) {
        Projet p = trouver(id);
        verifierProprietaire(p, idConnecte);
        if (!p.peutEtreSupprime()) {
            throw new RegleException("Un projet actif ne peut pas être supprimé. "
                    + "Passez-le en attente ou complété d'abord.");
        }
        String code = p.getCodeProjet();
        depot.delete(p);
        return code;
    }


    // ------------------------------------------------------------------ outils

    private void verifierProprietaire(Projet p, Long idConnecte) {
        // ENF-05 : le contrôle est fait ici, pas seulement en cachant un bouton
        if (!p.estGerePar(idConnecte)) {
            throw new RegleException("Vous ne pouvez modifier que vos propres projets.");
        }
    }

    /** Valide puis recopie les champs du formulaire dans le projet. */
    private void remplir(Projet p, FormulaireProjet f, Long idExistant) {
        String code = texte(f.getCode());
        if (code.isEmpty()) {
            throw new RegleException("Le code du projet est obligatoire.");
        }
        if (code.length() > 20) {
            throw new RegleException("Le code ne doit pas dépasser 20 caractères.");
        }
        boolean doublon = idExistant == null
                ? depot.existsByCodeProjetIgnoreCase(code)
                : depot.existsByCodeProjetIgnoreCaseAndIdProjetNot(code, idExistant);
        if (doublon) {
            throw new RegleException("Ce code de projet est déjà utilisé.");
        }

        String titre = texte(f.getTitre());
        if (titre.isEmpty()) {
            throw new RegleException("Le nom du projet est obligatoire.");
        }
        if (titre.length() > 100) {
            throw new RegleException("Le nom ne doit pas dépasser 100 caractères.");
        }

        BigDecimal budget = enNombre(f.getBudgetHeures());
        if (budget == null || budget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegleException("Le budget d'heures doit être un nombre supérieur à zéro.");
        }

        LocalDate debut = enDate(f.getDateDebut(), "de début");
        LocalDate echeance = enDate(f.getDateEcheance(), "d'échéance");
        if (debut == null || echeance == null) {
            throw new RegleException("Les deux dates sont obligatoires.");
        }
        if (echeance.isBefore(debut)) {
            throw new RegleException("L'échéance ne peut pas précéder la date de début.");
        }

        p.setCodeProjet(code.toUpperCase(Locale.ROOT));
        p.setTitre(titre);
        p.setDescription(texte(f.getDescription()));
        p.setHeuresEstimeesTotales(budget);
        p.setDateDebut(debut);
        p.setDateEcheance(echeance);
        p.setStatutProjet(enStatut(f.getStatut()));
    }

    private StatutProjet enStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return StatutProjet.EN_ATTENTE;
        }
        try {
            return StatutProjet.valueOf(valeur);
        } catch (IllegalArgumentException e) {
            throw new RegleException("Statut de projet inconnu.");
        }
    }

    private BigDecimal enNombre(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(valeur.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new RegleException("Le budget d'heures doit être un nombre.");
        }
    }

    private LocalDate enDate(String valeur, String lequel) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valeur.trim());
        } catch (DateTimeParseException e) {
            throw new RegleException("La date " + lequel + " n'est pas valide.");
        }
    }

    private String texte(String s) {
        return s == null ? "" : s.trim();
    }
}