package com.laginc.gestion.service;

import com.laginc.gestion.depot.ApprobationProjetDepot;
import com.laginc.gestion.depot.FeuilleTempsDepot;
import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.ApprobationProjet;
import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.SaisieTemps;
import com.laginc.gestion.modele.StatutApprobation;
import com.laginc.gestion.modele.StatutFeuille;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Feuilles de temps (US-08) et circuit d'approbation (US-17).
 * Une seule feuille par employé et par semaine, qui peut couvrir plusieurs
 * projets : chacun est approuvé séparément par le gestionnaire qui en répond.
 */
@Service
public class ServiceFeuilleTemps {

    private final FeuilleTempsDepot depot;
    private final ApprobationProjetDepot approbations;
    private final SaisieTempsDepot saisies;
    private final TacheDepot taches;
    private final UtilisateurDepot utilisateurs;

    public ServiceFeuilleTemps(FeuilleTempsDepot depot, ApprobationProjetDepot approbations,
                               SaisieTempsDepot saisies, TacheDepot taches,
                               UtilisateurDepot utilisateurs) {
        this.depot = depot;
        this.approbations = approbations;
        this.saisies = saisies;
        this.taches = taches;
        this.utilisateurs = utilisateurs;
    }

    // ------------------------------------------------------------------ lecture

    /** Lundi de la semaine qui contient ce jour. */
    public LocalDate lundiDeLaSemaine(LocalDate jour) {
        return jour.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** Les sept jours de la feuille, du lundi au dimanche. */
    public List<LocalDate> joursDeLaSemaine(FeuilleTemps feuille) {
        List<LocalDate> jours = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            jours.add(feuille.getSemaineDebut().plusDays(i));
        }
        return jours;
    }

    /** Feuille de cet employé pour cette semaine ; créée à vide au besoin. */
    @Transactional
    public FeuilleTemps feuilleDeLaSemaine(Long idEmploye, LocalDate jour) {
        LocalDate lundi = lundiDeLaSemaine(jour);
        return depot.findByEmployeIdUtilisateurAndSemaineDebut(idEmploye, lundi)
                .orElseGet(() -> {
                    Utilisateur employe = utilisateurs.findById(idEmploye)
                            .orElseThrow(() -> new RegleException("Employé introuvable."));
                    return depot.saveAndFlush(new FeuilleTemps(employe, lundi, lundi.plusDays(6)));
                });
    }

    @Transactional(readOnly = true)
    public FeuilleTemps trouver(Long idFeuille) {
        return depot.findById(idFeuille)
                .orElseThrow(() -> new RegleException("Cette feuille de temps n'existe pas."));
    }

    @Transactional(readOnly = true)
    public List<FeuilleTemps> mesFeuilles(Long idEmploye) {
        return depot.findByEmployeIdUtilisateurOrderBySemaineDebutDesc(idEmploye);
    }

    /** US-17 : ce qui attend la décision de ce gestionnaire, projet par projet. */
    @Transactional(readOnly = true)
    public List<ApprobationProjet> aApprouver(Long idGestionnaire) {
        return approbations.parStatutEtGestionnaire(StatutApprobation.SOUMISE, idGestionnaire);
    }

    @Transactional(readOnly = true)
    public long compterAApprouver(Long idGestionnaire) {
        return aApprouver(idGestionnaire).size();
    }

    /** US-08 : heures de la journée de cet employé, tous projets confondus. */
    @Transactional(readOnly = true)
    public BigDecimal heuresDuJour(Long idEmploye, LocalDate jour) {
        BigDecimal total = saisies.totalHeuresJour(idEmploye, jour);
        return total == null ? BigDecimal.ZERO : total;
    }

    // ------------------------------------------------------------------ écriture

    /** US-08 : ajoute une ligne d'heures après tous les contrôles. */
    @Transactional
    public FeuilleTemps ajouterSaisie(Long idEmploye, FormulaireSaisie f) {
        LocalDate jour = enDate(f.getDateSaisie());

        Tache tache = taches.findById(enId(f.getIdTache()))
                .orElseThrow(() -> new RegleException("Cette tâche n'existe pas."));

        // US-05 : un employé ne saisit que sur les tâches où il est affecté
        if (!tache.estAffecteA(idEmploye)) {
            throw new RegleException("Vous n'êtes pas affecté à cette tâche.");
        }
        // US-08 : aucune heure sur une tâche finie
        if (tache.isTerminee()) {
            throw new RegleException("Cette tâche est finie, elle n'accepte plus d'heures.");
        }

        FeuilleTemps feuille = feuilleDeLaSemaine(idEmploye, jour);
        if (!feuille.estModifiable()) {
            throw new RegleException("Cette feuille a déjà été soumise, elle n'accepte plus de saisie.");
        }

        verifierProjetOuvert(feuille, tache.getProjet());

        BigDecimal heures = enNombre(f.getHeures());
        if (heures.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegleException("Le nombre d'heures doit être supérieur à zéro.");
        }

        // US-08 : plafond de 16 h par journée, tous projets et toutes tâches confondus
        BigDecimal dejaDeclare = heuresDuJour(idEmploye, jour);
        if (dejaDeclare.add(heures).compareTo(FeuilleTemps.MAXIMUM_PAR_JOUR) > 0) {
            BigDecimal reste = FeuilleTemps.MAXIMUM_PAR_JOUR.subtract(dejaDeclare);
            throw new RegleException("Maximum de 16 h par jour. Vous avez déjà déclaré "
                    + dejaDeclare.stripTrailingZeros().toPlainString() + " h ce jour-là, il reste "
                    + reste.stripTrailingZeros().toPlainString() + " h.");
        }

        String commentaire = f.getCommentaire() == null ? "" : f.getCommentaire().trim();
        feuille.getSaisies().add(new SaisieTemps(feuille, tache, jour, heures, commentaire));
        return depot.saveAndFlush(feuille);
    }

    /**
     * US-08 : corriger une ligne existante plutôt que la supprimer et la refaire.
     * C'est le geste attendu après un rejet — et une manipulation de moins,
     * donc une occasion de se tromper en moins.
     *
     * La tâche et le jour ne changent pas : pour les corriger, il faut bien
     * supprimer la ligne, car ce n'est plus la même déclaration.
     */
    @Transactional
    public FeuilleTemps modifierSaisie(Long idEmploye, Long idSaisie, String valeurHeures, String commentaire) {
        SaisieTemps saisie = saisies.findById(idSaisie)
                .orElseThrow(() -> new RegleException("Cette ligne n'existe pas."));
        FeuilleTemps feuille = saisie.getFeuille();

        verifierProprietaire(feuille, idEmploye);
        if (!feuille.estModifiable()) {
            throw new RegleException("Cette feuille a déjà été soumise, elle ne peut plus être modifiée.");
        }

        verifierProjetOuvert(feuille, saisie.getTache().getProjet());
        if (saisie.getTache().isTerminee()) {
            throw new RegleException("Cette tâche est finie, ses heures ne peuvent plus être modifiées.");
        }

        BigDecimal heures = enNombre(valeurHeures);
        if (heures.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegleException("Le nombre d'heures doit être supérieur à zéro.");
        }

        // US-08 : plafond de 16 h. On retire d'abord la valeur actuelle du total
        // du jour, sinon cette ligne se compterait deux fois.
        BigDecimal autres = heuresDuJour(idEmploye, saisie.getDateSaisie())
                .subtract(saisie.getHeuresTravaillees());
        if (autres.add(heures).compareTo(FeuilleTemps.MAXIMUM_PAR_JOUR) > 0) {
            BigDecimal reste = FeuilleTemps.MAXIMUM_PAR_JOUR.subtract(autres);
            throw new RegleException("Maximum de 16 h par jour. Les autres lignes de ce jour totalisent "
                    + autres.stripTrailingZeros().toPlainString() + " h, il reste "
                    + reste.stripTrailingZeros().toPlainString() + " h.");
        }

        saisie.modifier(heures, commentaire == null ? "" : commentaire.trim());
        return depot.saveAndFlush(feuille);
    }

    @Transactional
    public FeuilleTemps supprimerSaisie(Long idEmploye, Long idSaisie) {
        SaisieTemps saisie = saisies.findById(idSaisie)
                .orElseThrow(() -> new RegleException("Cette ligne n'existe pas."));
        FeuilleTemps feuille = saisie.getFeuille();

        verifierProprietaire(feuille, idEmploye);
        if (!feuille.estModifiable()) {
            throw new RegleException("Cette feuille a déjà été soumise, elle ne peut plus être modifiée.");
        }

        verifierProjetOuvert(feuille, saisie.getTache().getProjet());

        feuille.getSaisies().remove(saisie);
        return depot.saveAndFlush(feuille);
    }

    /**
     * US-17 : l'employé soumet sa semaine. Une demande d'approbation est créée
     * pour chaque projet présent dans la feuille.
     */
    @Transactional
    public FeuilleTemps soumettre(Long idEmploye, Long idFeuille) {
        FeuilleTemps feuille = trouver(idFeuille);
        verifierProprietaire(feuille, idEmploye);

        if (!feuille.estModifiable()) {
            throw new RegleException("Cette feuille a déjà été soumise.");
        }
        if (feuille.getSaisies().isEmpty()) {
            throw new RegleException("Une feuille vide ne peut pas être soumise.");
        }

        synchroniserApprobations(feuille);
        feuille.setStatutFeuille(StatutFeuille.SOUMISE);
        feuille.setDateSoumission(LocalDateTime.now());
        return depot.saveAndFlush(feuille);
    }

    /** US-17 : le gestionnaire approuve la part de feuille qui relève de son projet. */
    @Transactional
    public ApprobationProjet approuver(Long idApprobation, Long idGestionnaire) {
        ApprobationProjet a = trouverApprobation(idApprobation);
        verifierApprobateur(a, idGestionnaire);
        if (!a.isEnAttente()) {
            throw new RegleException("Cette décision a déjà été prise.");
        }

        a.setStatutApprobation(StatutApprobation.APPROUVEE);
        a.setApprobateur(utilisateurs.findById(idGestionnaire).orElse(null));
        a.setDateDecision(LocalDateTime.now());
        a.setCommentaireRejet(null);

        FeuilleTemps feuille = a.getFeuille();
        recalculerStatut(feuille);
        depot.saveAndFlush(feuille);
        return a;
    }

    /**
     * US-17 : le rejet doit être motivé. Il ne rouvre que le projet concerné —
     * les autres projets de la même semaine gardent leur verrou.
     */
    @Transactional
    public ApprobationProjet rejeter(Long idApprobation, Long idGestionnaire, String motif) {
        ApprobationProjet a = trouverApprobation(idApprobation);
        verifierApprobateur(a, idGestionnaire);
        if (!a.isEnAttente()) {
            throw new RegleException("Cette décision a déjà été prise.");
        }

        String commentaire = motif == null ? "" : motif.trim();
        if (commentaire.isEmpty()) {
            throw new RegleException("Un rejet doit être motivé.");
        }
        if (commentaire.length() > 255) {
            throw new RegleException("Le motif ne doit pas dépasser 255 caractères.");
        }

        a.setStatutApprobation(StatutApprobation.REJETEE);
        a.setCommentaireRejet(commentaire);
        a.setApprobateur(utilisateurs.findById(idGestionnaire).orElse(null));
        a.setDateDecision(LocalDateTime.now());

        FeuilleTemps feuille = a.getFeuille();
        recalculerStatut(feuille);
        depot.saveAndFlush(feuille);
        return a;
    }

    // ------------------------------------------------------------------ outils

    @Transactional(readOnly = true)
    public ApprobationProjet trouverApprobation(Long id) {
        return approbations.findById(id)
                .orElseThrow(() -> new RegleException("Cette demande d'approbation n'existe pas."));
    }

    /**
     * Aligne les demandes d'approbation sur les projets réellement présents.
     * On réutilise les lignes existantes au lieu de tout recréer : supprimer puis
     * réinsérer le même couple (feuille, projet) ferait passer l'INSERT avant le
     * DELETE et violerait uq_approbation — la même mécanique que uq_affectation.
     */
    private void synchroniserApprobations(FeuilleTemps feuille) {
        List<Projet> projets = feuille.getProjets();
        List<Long> ids = projets.stream().map(Projet::getIdProjet).toList();

        // ENF-12 : une décision déjà approuvée ne se retire jamais, même si plus
        // aucune ligne ne subsiste pour ce projet — sinon le verrou s'évaporerait.
        feuille.getApprobations().removeIf(
                a -> !a.isApprouvee() && !ids.contains(a.getProjet().getIdProjet()));

        for (Projet p : projets) {
            ApprobationProjet existante = feuille.getApprobations().stream()
                    .filter(a -> a.getProjet().getIdProjet().equals(p.getIdProjet()))
                    .findFirst()
                    .orElse(null);
            if (existante == null) {
                feuille.getApprobations().add(new ApprobationProjet(feuille, p));
            } else if (!existante.isApprouvee()) {
                // resoumission après rejet : seules les décisions non approuvées
                // repartent à zéro. Un projet approuvé n'est pas resoumis.
                existante.setStatutApprobation(StatutApprobation.SOUMISE);
                existante.setApprobateur(null);
                existante.setDateDecision(null);
                existante.setCommentaireRejet(null);
            }
        }
    }

    /** Le statut de la feuille découle des décisions prises projet par projet. */
    private void recalculerStatut(FeuilleTemps feuille) {
        List<ApprobationProjet> liste = feuille.getApprobations();
        if (liste.isEmpty()) {
            feuille.setStatutFeuille(StatutFeuille.BROUILLON);
        } else if (liste.stream().anyMatch(ApprobationProjet::isRejetee)) {
            feuille.setStatutFeuille(StatutFeuille.REJETEE);
        } else if (liste.stream().allMatch(ApprobationProjet::isApprouvee)) {
            feuille.setStatutFeuille(StatutFeuille.APPROUVEE);
        } else {
            feuille.setStatutFeuille(StatutFeuille.SOUMISE);
        }
    }

    private void verifierProprietaire(FeuilleTemps feuille, Long idEmploye) {
        // ENF-05 : contrôle côté serveur
        if (!feuille.getEmploye().getIdUtilisateur().equals(idEmploye)) {
            throw new RegleException("Cette feuille de temps ne vous appartient pas.");
        }
    }

    private void verifierApprobateur(ApprobationProjet a, Long idGestionnaire) {
        Utilisateur decideur = utilisateurs.findById(idGestionnaire)
                .orElseThrow(() -> new RegleException("Utilisateur introuvable."));

        // US-17 : deux questions distinctes dans un modèle multi-projets.
        // D'abord le rôle — cette feuille me concerne-t-elle ? Puis le projet —
        // cette décision-là est-elle la mienne ?
        if (!decideur.peutApprouver(a.getFeuille())) {
            throw new RegleException("Vous n'avez pas à vous prononcer sur cette feuille de temps.");
        }
        if (!a.getProjet().estGerePar(idGestionnaire)) {
            throw new RegleException("Ce projet n'est pas sous votre responsabilité.");
        }
    }

    private LocalDate enDate(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleException("La date est obligatoire.");
        }
        try {
            return LocalDate.parse(valeur.trim());
        } catch (DateTimeParseException e) {
            throw new RegleException("Date invalide.");
        }
    }

    /**
     * US-17 : un projet n'est corrigeable que tant qu'il n'est pas parti en
     * approbation, ou s'il en est revenu rejeté. Le contrôle est par projet et
     * non par feuille : dans une semaine multi-projets, le rejet de l'un ne
     * rouvre pas les autres.
     */
    private void verifierProjetOuvert(FeuilleTemps feuille, Projet projet) {
        ApprobationProjet decision = feuille.approbationDuProjet(projet.getIdProjet());
        if (decision == null || decision.isRejetee()) {
            return;
        }
        if (decision.isApprouvee()) {
            throw new RegleException("Les heures du projet « " + projet.getTitre()
                    + " » ont été approuvées : elles sont verrouillées.");
        }
        throw new RegleException("Les heures du projet « " + projet.getTitre()
                + " » attendent la décision de son gestionnaire : elles ne sont plus modifiables.");
    }

    private BigDecimal enNombre(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleException("Le nombre d'heures est obligatoire.");
        }
        try {
            return new BigDecimal(valeur.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new RegleException("Le nombre d'heures doit être un nombre.");
        }
    }

    private Long enId(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleException("La tâche est obligatoire.");
        }
        try {
            return Long.valueOf(valeur.trim());
        } catch (NumberFormatException e) {
            throw new RegleException("Identifiant de tâche invalide.");
        }
    }
}