package com.laginc.gestion.service;

import com.laginc.gestion.depot.FeuilleTempsDepot;
import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final TacheDepot tacheDepot;
    private final FeuilleTempsDepot feuilles;
    private final ServiceTache taches;

    public ServiceProjet(ProjetDepot depot, UtilisateurDepot utilisateurs, TacheDepot tacheDepot,
                         FeuilleTempsDepot feuilles, ServiceTache taches) {
        this.depot = depot;
        this.utilisateurs = utilisateurs;
        this.tacheDepot = tacheDepot;
        this.feuilles = feuilles;
        this.taches = taches;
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
        supprimerAvecContenu(p);
        return code;
    }

    // ------------------------------------------------------------------ modèles (US-14, 15, 16)

    @Transactional(readOnly = true)
    public List<Projet> modeles() {
        return depot.findByEstTemplateTrueOrderByTitreAsc();
    }

    /** US-14 : copie le projet et son arbre de tâches dans un nouveau modèle. */
    @Transactional
    public Projet sauvegarderCommeModele(Long idProjet, String nomModele, Long idConnecte) {
        Projet source = trouver(idProjet);
        verifierProprietaire(source, idConnecte);
        if (source.isEstTemplate()) {
            throw new RegleException("Ce projet est déjà un modèle.");
        }
        String nom = texte(nomModele).isEmpty() ? source.getTitre() : texte(nomModele);
        if (nom.length() > 100) {
            throw new RegleException("Le nom du modèle ne doit pas dépasser 100 caractères.");
        }

        Projet modele = new Projet();
        modele.setCodeProjet(codeModeleLibre());
        modele.setTitre(nom);
        modele.setDescription(source.getDescription());
        modele.setHeuresEstimeesTotales(source.getHeuresEstimeesTotales());
        modele.setStatutProjet(StatutProjet.EN_ATTENTE);
        modele.setEstTemplate(true);
        modele.setGestionnaire(source.getGestionnaire());
        modele = depot.saveAndFlush(modele);
        copierTaches(source, modele);
        return modele;
    }

    /** US-15 : nouveau projet à partir d'un modèle ; le modèle lui-même n'est pas modifié. */
    @Transactional
    public Projet creerDepuisModele(Long idModele, FormulaireProjet f, Long idConnecte) {
        Projet modele = trouver(idModele);
        if (!modele.isEstTemplate()) {
            throw new RegleException("Ce projet n'est pas un modèle.");
        }
        Projet projet = creer(f, idConnecte);
        copierTaches(modele, projet);
        return projet;
    }

    /** US-16 : suppression d'un modèle, seulement si le code tapé correspond (confirmation explicite). */
    @Transactional
    public String supprimerModele(Long idModele, String confirmation, Long idConnecte) {
        Projet modele = trouver(idModele);
        if (!modele.isEstTemplate()) {
            throw new RegleException("Ce projet n'est pas un modèle.");
        }
        if (!modele.estGerePar(idConnecte)) {
            throw new RegleException("Vous ne pouvez supprimer que vos propres modèles.");
        }
        if (!modele.getCodeProjet().equalsIgnoreCase(texte(confirmation))) {
            throw new RegleException("Le code tapé ne correspond pas au code du modèle : rien n'a été supprimé.");
        }
        String titre = modele.getTitre();
        supprimerAvecContenu(modele);
        return titre;
    }

    /** Copie l'arbre des tâches (noms, descriptions, heures estimées), sans affectations ni heures saisies. */
    private void copierTaches(Projet source, Projet cible) {
        Map<Long, Tache> copies = new HashMap<>();
        for (Tache t : taches.tachesDuProjet(source.getIdProjet())) {   // les parentes avant leurs sous-tâches
            Tache copie = new Tache();
            copie.setProjet(cible);
            copie.setNomTache(t.getNomTache());
            copie.setDescription(t.getDescription());
            copie.setHeuresEstimees(t.getHeuresEstimees());
            copie.setStatutTache(StatutTache.BACKLOG);
            copie.setTacheParente(t.getTacheParente() == null ? null : copies.get(t.getTacheParente().getIdTache()));
            copies.put(t.getIdTache(), tacheDepot.save(copie));
        }
        tacheDepot.flush();
    }

    /** Supprime un projet avec ses feuilles de temps, ses tâches (les plus profondes d'abord) et leurs affectations. */
    private void supprimerAvecContenu(Projet p) {
        feuilles.deleteAll(feuilles.findByProjetIdProjet(p.getIdProjet()));
        feuilles.flush();
        List<Tache> ordre = new ArrayList<>(taches.tachesDuProjet(p.getIdProjet()));
        Collections.reverse(ordre);
        for (Tache t : ordre) {
            tacheDepot.delete(t);
            tacheDepot.flush();
        }
        depot.delete(p);
        depot.flush();
    }

    private String codeModeleLibre() {
        int n = depot.findByEstTemplateTrueOrderByTitreAsc().size() + 1;
        String code;
        do {
            code = String.format("MOD-%03d", n++);
        } while (depot.existsByCodeProjetIgnoreCase(code));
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