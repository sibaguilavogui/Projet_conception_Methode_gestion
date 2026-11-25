package com.laginc.gestion.service;

import com.laginc.gestion.depot.FeuilleTempsDepot;
import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.SaisieTemps;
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
 * Une feuille couvre un employé, un projet et une semaine ; elle est approuvée
 * par le gestionnaire du projet concerné.
 */
@Service
public class ServiceFeuilleTemps {

    private final FeuilleTempsDepot depot;
    private final SaisieTempsDepot saisies;
    private final TacheDepot taches;
    private final ProjetDepot projets;
    private final UtilisateurDepot utilisateurs;

    public ServiceFeuilleTemps(FeuilleTempsDepot depot, SaisieTempsDepot saisies, TacheDepot taches,
                               ProjetDepot projets, UtilisateurDepot utilisateurs) {
        this.depot = depot;
        this.saisies = saisies;
        this.taches = taches;
        this.projets = projets;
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

    /** Feuille de cet employé pour ce projet et cette semaine ; créée à vide au besoin. */
    @Transactional
    public FeuilleTemps feuilleDeLaSemaine(Long idEmploye, Long idProjet, LocalDate jour) {
        LocalDate lundi = lundiDeLaSemaine(jour);
        return depot.findByEmployeIdUtilisateurAndProjetIdProjetAndSemaineDebut(idEmploye, idProjet, lundi)
                .orElseGet(() -> {
                    Utilisateur employe = utilisateurs.findById(idEmploye)
                            .orElseThrow(() -> new RegleException("Employé introuvable."));
                    Projet projet = projets.findById(idProjet)
                            .orElseThrow(() -> new RegleException("Ce projet n'existe pas."));
                    return depot.saveAndFlush(new FeuilleTemps(employe, projet, lundi, lundi.plusDays(6)));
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

    /** US-17 : feuilles soumises sur les projets de ce gestionnaire. */
    @Transactional(readOnly = true)
    public List<FeuilleTemps> aApprouver(Long idGestionnaire) {
        return depot.findByStatutFeuilleOrderByDateSoumissionAsc(StatutFeuille.SOUMISE).stream()
                .filter(f -> f.getProjet().estGerePar(idGestionnaire))
                .toList();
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

    /** US-12 : heures réellement déclarées sur une tâche. */
    @Transactional(readOnly = true)
    public BigDecimal heuresReelles(Long idTache) {
        BigDecimal total = saisies.totalHeuresTache(idTache);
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
        // US-08 : aucune heure sur une tâche terminée
        if (tache.isTerminee()) {
            throw new RegleException("Cette tâche est terminée, elle n'accepte plus d'heures.");
        }

        // La feuille découle de la tâche : son projet et la semaine du jour saisi
        FeuilleTemps feuille = feuilleDeLaSemaine(idEmploye, tache.getProjet().getIdProjet(), jour);
        if (!feuille.estModifiable()) {
            throw new RegleException("Cette feuille a déjà été soumise, elle n'accepte plus de saisie.");
        }

        BigDecimal heures = enNombre(f.getHeures());
        if (heures.compareTo(BigDecimal.ZERO) <= 0) {
            throw new RegleException("Le nombre d'heures doit être supérieur à zéro.");
        }

        // US-08 : plafond de 16 h par journée, tous projets et toutes tâches confondus
        BigDecimal dejaDeclare = heuresDuJour(idEmploye, jour);
        if (dejaDeclare.add(heures).compareTo(FeuilleTemps.MAXIMUM_PAR_JOUR) > 0) {
            BigDecimal reste = FeuilleTemps.MAXIMUM_PAR_JOUR.subtract(dejaDeclare);
            throw new RegleException("Maximum de 16 h par jour, tous projets confondus. Vous avez déjà déclaré "
                    + dejaDeclare.stripTrailingZeros().toPlainString() + " h ce jour-là, il reste "
                    + reste.stripTrailingZeros().toPlainString() + " h.");
        }

        String commentaire = f.getCommentaire() == null ? "" : f.getCommentaire().trim();
        feuille.getSaisies().add(new SaisieTemps(feuille, tache, jour, heures, commentaire));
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

        feuille.getSaisies().remove(saisie);
        return depot.saveAndFlush(feuille);
    }

    /** US-17 : l'employé soumet sa semaine ; elle se verrouille jusqu'à la décision. */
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

        feuille.setStatutFeuille(StatutFeuille.SOUMISE);
        feuille.setDateSoumission(LocalDateTime.now());
        feuille.setCommentaireRejet(null);
        return depot.saveAndFlush(feuille);
    }

    /** US-17 : le gestionnaire du projet approuve ; la feuille devient définitive. */
    @Transactional
    public FeuilleTemps approuver(Long idFeuille, Long idGestionnaire) {
        FeuilleTemps feuille = trouver(idFeuille);
        verifierApprobateur(feuille, idGestionnaire);

        if (!feuille.isSoumise()) {
            throw new RegleException("Seule une feuille soumise peut être approuvée.");
        }

        feuille.setStatutFeuille(StatutFeuille.APPROUVEE);
        feuille.setApprobateur(utilisateurs.findById(idGestionnaire).orElse(null));
        feuille.setDateApprobation(LocalDateTime.now());
        return depot.saveAndFlush(feuille);
    }

    /** US-17 : le rejet rouvre la feuille et doit être motivé. */
    @Transactional
    public FeuilleTemps rejeter(Long idFeuille, Long idGestionnaire, String motif) {
        FeuilleTemps feuille = trouver(idFeuille);
        verifierApprobateur(feuille, idGestionnaire);

        if (!feuille.isSoumise()) {
            throw new RegleException("Seule une feuille soumise peut être rejetée.");
        }
        String commentaire = motif == null ? "" : motif.trim();
        if (commentaire.isEmpty()) {
            throw new RegleException("Un rejet doit être motivé.");
        }
        if (commentaire.length() > 255) {
            throw new RegleException("Le motif ne doit pas dépasser 255 caractères.");
        }

        feuille.setStatutFeuille(StatutFeuille.REJETEE);
        feuille.setCommentaireRejet(commentaire);
        feuille.setApprobateur(utilisateurs.findById(idGestionnaire).orElse(null));
        feuille.setDateApprobation(LocalDateTime.now());
        return depot.saveAndFlush(feuille);
    }

    // ------------------------------------------------------------------ outils

    private void verifierProprietaire(FeuilleTemps feuille, Long idEmploye) {
        // ENF-05 : contrôle côté serveur
        if (!feuille.getEmploye().getIdUtilisateur().equals(idEmploye)) {
            throw new RegleException("Cette feuille de temps ne vous appartient pas.");
        }
    }

    private void verifierApprobateur(FeuilleTemps feuille, Long idGestionnaire) {
        if (!feuille.getProjet().estGerePar(idGestionnaire)) {
            throw new RegleException("Cette feuille ne concerne aucun de vos projets.");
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