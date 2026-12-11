package com.laginc.gestion.service;

import com.laginc.gestion.depot.ApprobationProjetDepot;
import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.GestionnaireProjet;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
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
    private final TacheDepot taches;
    private final SaisieTempsDepot saisies;
    private final ApprobationProjetDepot approbations;

    public ServiceProjet(ProjetDepot depot, UtilisateurDepot utilisateurs, TacheDepot taches,
                         SaisieTempsDepot saisies, ApprobationProjetDepot approbations) {
        this.depot = depot;
        this.utilisateurs = utilisateurs;
        this.taches = taches;
        this.saisies = saisies;
        this.approbations = approbations;
    }

    // ------------------------------------------------------------------ lecture

    /** US-05 : tout le monde voit tous les projets ; seuls les siens sont modifiables. */
    @Transactional(readOnly = true)
    public List<Projet> lister(String recherche, String statut, boolean mesProjets, Long idConnecte) {
        String q = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        // « Mes projets », c'est très exactement ceux que je peux modifier.
        Utilisateur moi = mesProjets ? connecte(idConnecte) : null;
        return depot.findAllByOrderByCodeProjetAsc().stream()
                .filter(p -> !p.isEstTemplate())
                .filter(p -> q.isEmpty()
                        || p.getCodeProjet().toLowerCase(Locale.ROOT).contains(q)
                        || p.getTitre().toLowerCase(Locale.ROOT).contains(q))
                .filter(p -> statut == null || statut.isBlank() || p.getStatutProjet().name().equals(statut))
                .filter(p -> !mesProjets || moi.peutModifier(p))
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

    /** US-01 : vérification à la volée pendant la saisie du formulaire. */
    @Transactional(readOnly = true)
    public boolean codeDisponible(String code, Long idExistant) {
        String valeur = texte(code).toUpperCase(Locale.ROOT);
        if (valeur.isEmpty() || valeur.length() > 20) {
            return false;
        }
        return idExistant == null
                ? !depot.existsByCodeProjetIgnoreCase(valeur)
                : !depot.existsByCodeProjetIgnoreCaseAndIdProjetNot(valeur, idExistant);
    }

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
        if (!(gestionnaire instanceof GestionnaireProjet)) {
            throw new RegleException("Seul un gestionnaire de projet peut créer un projet.");
        }

        Projet p = new Projet();
        remplir(p, f, null);
        p.setGestionnaire(gestionnaire);

        try {
            return depot.saveAndFlush(p);
        } catch (DataIntegrityViolationException e) {
            throw refusDeLaBase(e, f);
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
            throw refusDeLaBase(e, f);
        }
    }

    /** US-06 : ni un projet actif, ni un projet portant des heures saisies. */
    @Transactional
    public String supprimer(Long id, Long idConnecte) {
        Projet p = trouver(id);
        verifierProprietaire(p, idConnecte);

        if (!p.peutEtreSupprime()) {
            throw new RegleException("Un projet actif ne peut pas être supprimé. "
                    + "Passez-le en attente ou complété d'abord.");
        }
        // ENF-12 : supprimer ce projet effacerait en cascade des saisies de
        // feuilles de temps, dont certaines déjà approuvées. Le verrou
        // d'approbation serait contourné par la bande.
        if (saisies.countByTacheProjetIdProjet(id) > 0) {
            throw new RegleException("Des heures ont été saisies sur ce projet : "
                    + "il ne peut plus être supprimé.");
        }

        String code = p.getCodeProjet();

        // L'ordre compte : les demandes d'approbation, puis les tâches des plus
        // profondes vers les racines, puis le projet. Hibernate regroupe les
        // suppressions par type d'entité, d'où les flush qui lui imposent la main.
        approbations.deleteAll(approbations.findByProjetIdProjet(id));
        approbations.flush();

        List<Tache> arbre = new ArrayList<>(taches.findByProjetIdProjetOrderByIdTacheAsc(id));
        arbre.sort((a, b) -> Integer.compare(b.getNiveau(), a.getNiveau()));
        taches.deleteAll(arbre);
        taches.flush();

        depot.delete(p);
        return code;
    }

    // ------------------------------------------------------------------ outils

    /**
     * Une violation d'intégrité n'est pas forcément un code en double.
     * Attention : la session Hibernate est morte dès qu'une erreur d'intégrité
     * survient. Interdiction absolue d'interroger la base ici, sinon l'auto-flush
     * fait exploser la requête avec une AssertionFailure.
     */
    private RegleException refusDeLaBase(DataIntegrityViolationException e, FormulaireProjet f) {
        Throwable racine = e;
        while (racine.getCause() != null) {
            racine = racine.getCause();
        }
        String motif = racine.getMessage() == null ? "" : racine.getMessage();

        if (motif.toLowerCase().contains("code_projet")) {
            return new RegleException("Ce code de projet est déjà utilisé.");
        }
        return new RegleException("La base a refusé l'enregistrement : " + motif);
    }

    private void verifierProprietaire(Projet p, Long idConnecte) {
        // ENF-05 : le contrôle est fait ici, pas seulement en cachant un bouton.
        // C'est le rôle de l'utilisateur qui répond, par polymorphisme.
        if (!connecte(idConnecte).peutModifier(p)) {
            throw new RegleException("Vous ne pouvez modifier que vos propres projets.");
        }
    }

    /** L'utilisateur connecté, en entité : il faut l'objet pour appeler ses méthodes. */
    private Utilisateur connecte(Long idConnecte) {
        return utilisateurs.findById(idConnecte)
                .orElseThrow(() -> new RegleException("Utilisateur introuvable."));
    }

    /**
     * Valide puis recopie les champs du formulaire dans le projet.
     * La date de création n'est jamais saisie : le système la fixe au jour
     * de l'enregistrement et elle ne bouge plus ensuite.
     */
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
            throw new RegleException("Ce code de projet est déjà utilisé.");        }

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

        LocalDate echeance = enDate(f.getDateEcheance(), "d'échéance");

        // Un modèle n'a pas d'échéance : c'est un squelette, pas un projet daté.
        // Et le drapeau ne se pose qu'à la création — basculer un projet vivant
        // en modèle le ferait disparaître de la liste et de « Estimé vs réel ».
        boolean modele = idExistant == null ? f.isEstTemplate() : p.isEstTemplate();

        if (!modele && echeance == null) {
            throw new RegleException("La date d'échéance est obligatoire.");
        }

        if (idExistant == null) {
            LocalDate aujourdhui = LocalDate.now();
            if (!modele && !echeance.isAfter(aujourdhui)) {
                throw new RegleException("L'échéance doit être postérieure à aujourd'hui.");
            }
            p.setDateDebut(aujourdhui);
            p.setEstTemplate(f.isEstTemplate());
        } else {
            LocalDate creation = p.getDateDebut();
            if (echeance != null && creation != null && echeance.isBefore(creation)) {
                throw new RegleException("L'échéance ne peut pas précéder la date de création du projet ("
                        + creation + ").");
            }
        }

        p.setCodeProjet(code.toUpperCase(Locale.ROOT));
        p.setTitre(titre);
        p.setDescription(texte(f.getDescription()));
        p.setHeuresEstimeesTotales(budget);
        verifierCloture(p, enStatut(f.getStatut()), idExistant);

        p.setDateEcheance(echeance);
        p.setStatutProjet(enStatut(f.getStatut()));
    }

    /**
     * Un projet ne se clôture pas tant qu'il reste du travail ouvert : c'est la
     * règle déjà appliquée aux tâches parentes, remontée d'un cran. Sans elle,
     * « Complété » et le pourcentage d'avancement peuvent se contredire.
     *
     * Le contrôle ne porte que sur la *transition* vers Complété : un projet déjà
     * clôturé avant cette règle reste modifiable, et un projet abandonné se gare
     * en « En attente », d'où il reste supprimable.
     */
    private void verifierCloture(Projet p, StatutProjet nouveau, Long idExistant) {
        if (nouveau != StatutProjet.COMPLETE
                || idExistant == null
                || p.getStatutProjet() == StatutProjet.COMPLETE) {
            return;
        }

        long restantes = taches.findByProjetIdProjetOrderByIdTacheAsc(idExistant).stream()
                .filter(t -> !t.isTerminee())
                .count();
        if (restantes > 0) {
            throw new RegleException("Ce projet ne peut pas être marqué « Complété » : "
                    + restantes + (restantes == 1 ? " tâche n'est pas finie." : " tâches ne sont pas finies.")
                    + " Terminez-les dans le tableau Kanban, ou laissez le projet « En attente ».");
        }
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