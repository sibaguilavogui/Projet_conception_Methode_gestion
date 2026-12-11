package com.laginc.gestion.service;

import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Affectation;
import com.laginc.gestion.modele.Employe;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de gestion des tâches (US-02, US-03, US-04).
 * Un gestionnaire ne manipule que les tâches de ses propres projets (US-06).
 */
@Service
public class ServiceTache {

    private final TacheDepot depot;
    private final ProjetDepot projets;
    private final UtilisateurDepot utilisateurs;

    public ServiceTache(TacheDepot depot, ProjetDepot projets, UtilisateurDepot utilisateurs) {
        this.depot = depot;
        this.projets = projets;
        this.utilisateurs = utilisateurs;
    }

    // ------------------------------------------------------------------ lecture

    /**
     * Tâches des projets du gestionnaire, rangées en arbre :
     * chaque sous-tâche suit immédiatement sa tâche parente.
     */
    @Transactional(readOnly = true)
    public List<Tache> lister(Long idGestionnaire, String recherche, Long idProjet, String statut) {
        List<Tache> siennes = depot.findAllByOrderByIdTacheAsc().stream()
                .filter(t -> t.getProjet().estGerePar(idGestionnaire))
                .filter(t -> idProjet == null || t.getProjet().getIdProjet().equals(idProjet))
                .toList();

        List<Tache> ordonnees = new ArrayList<>();
        siennes.stream().filter(Tache::isRacine).forEach(r -> empiler(r, siennes, ordonnees));
        siennes.stream().filter(t -> !ordonnees.contains(t)).forEach(ordonnees::add);

        String q = recherche == null ? "" : recherche.trim().toLowerCase(Locale.ROOT);
        return ordonnees.stream()
                .filter(t -> q.isEmpty() || t.getNomTache().toLowerCase(Locale.ROOT).contains(q))
                .filter(t -> statut == null || statut.isBlank() || t.getStatutTache().name().equals(statut))
                .toList();
    }

    private void empiler(Tache tache, List<Tache> source, List<Tache> resultat) {
        resultat.add(tache);
        source.stream()
                .filter(t -> t.getTacheParente() != null
                        && t.getTacheParente().getIdTache().equals(tache.getIdTache()))
                .forEach(enfant -> empiler(enfant, source, resultat));
    }

    @Transactional(readOnly = true)
    public Tache trouver(Long id) {
        return depot.findById(id).orElseThrow(() -> new RegleException("Cette tâche n'existe pas."));
    }

    /** Tâches d'un projet, pour la liste « tâche parente » du formulaire. */
    @Transactional(readOnly = true)
    public List<Tache> tachesDuProjet(Long idProjet) {
        List<Tache> toutes = depot.findByProjetIdProjetOrderByIdTacheAsc(idProjet);
        List<Tache> ordonnees = new ArrayList<>();
        toutes.stream().filter(Tache::isRacine).forEach(r -> empiler(r, toutes, ordonnees));
        return ordonnees;
    }

    /** US-03 : employés actifs, seuls candidats à une affectation. */
    @Transactional(readOnly = true)
    public List<Utilisateur> employesAssignables() {
        return utilisateurs.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(u -> u instanceof Employe)
                .filter(Utilisateur::isActif)
                .toList();
    }

    /** Tâches non terminées des projets du gestionnaire. */
    @Transactional(readOnly = true)
    public long compterOuvertes(Long idGestionnaire) {
        return depot.findAllByOrderByIdTacheAsc().stream()
                .filter(t -> t.getProjet().estGerePar(idGestionnaire))
                .filter(t -> !t.isTerminee())
                .count();
    }

    /** US-03 : les tâches sur lesquelles cet employé est affecté. */
    @Transactional(readOnly = true)
    public List<Tache> mesTaches(Long idEmploye) {
        return depot.findAllByOrderByIdTacheAsc().stream()
                .filter(t -> t.estAffecteA(idEmploye))
                .toList();
    }

    // ------------------------------------------------------------------ écriture

    @Transactional
    public Tache creer(FormulaireTache f, Long idConnecte) {
        Tache t = new Tache();
        remplir(t, f, idConnecte);
        return depot.saveAndFlush(t);
    }

    @Transactional
    public Tache modifier(Long id, FormulaireTache f, Long idConnecte) {
        Tache t = trouver(id);
        verifierProprietaire(t, idConnecte);
        remplir(t, f, idConnecte);
        return depot.saveAndFlush(t);
    }
    /**
     * US-04 : déplacement d'une carte du Kanban.
     * Une tâche parente ne peut pas être finie avant ses sous-tâches, sinon
     * l'avancement du projet compterait son enveloppe entière comme faite.
     */
    @Transactional
    public Tache changerStatut(Long id, String statut, Long idConnecte) {
        Tache t = trouver(id);
        verifierProprietaire(t, idConnecte);

        StatutTache nouveau = enStatut(statut);
        if (nouveau == StatutTache.FINI) {
            for (Tache enfant : t.getSousTaches()) {
                if (!enfant.isTerminee()) {
                    throw new RegleException("« " + enfant.getNomTache() + " » n'est pas finie. "
                            + "Terminez les sous-tâches avant la tâche parente.");
                }
            }
        }

        t.setStatutTache(nouveau);
        return depot.saveAndFlush(t);
    }

    /**
     * Supprime la tâche et toute sa descendance.
     * Retourne le nombre de sous-tâches emportées au passage.
     */
    @Transactional
    public int supprimer(Long id, Long idConnecte) {
        Tache t = trouver(id);
        verifierProprietaire(t, idConnecte);

        List<Tache> aSupprimer = new ArrayList<>();
        collecter(t, aSupprimer);
        Collections.reverse(aSupprimer);   // les plus profondes en premier

        depot.deleteAll(aSupprimer);
        return aSupprimer.size() - 1;
    }

    /** Rassemble une tâche et toute sa descendance. */
    private void collecter(Tache tache, List<Tache> resultat) {
        resultat.add(tache);
        for (Tache sousTache : tache.getSousTaches()) {
            collecter(sousTache, resultat);
        }
    }

    // ------------------------------------------------------------------ outils

    private void verifierProprietaire(Tache t, Long idConnecte) {
        // ENF-05 : contrôle côté serveur, pas seulement en cachant un bouton.
        // C'est le rôle de l'utilisateur qui répond, par polymorphisme.
        if (!connecte(idConnecte).peutModifier(t.getProjet())) {
            throw new RegleException("Vous ne pouvez modifier que les tâches de vos propres projets.");
        }
    }

    /** L'utilisateur connecté, en entité : il faut l'objet pour appeler ses méthodes. */
    private Utilisateur connecte(Long idConnecte) {
        return utilisateurs.findById(idConnecte)
                .orElseThrow(() -> new RegleException("Utilisateur introuvable."));
    }

    /** Valide puis recopie les champs du formulaire dans la tâche. */
    private void remplir(Tache t, FormulaireTache f, Long idConnecte) {
        Projet projet = projets.findById(enId(f.getIdProjet(), "projet"))
                .orElseThrow(() -> new RegleException("Ce projet n'existe pas."));
        if (!connecte(idConnecte).peutModifier(projet)) {
            throw new RegleException("Vous ne pouvez ajouter des tâches qu'à vos propres projets.");
        }

        String nom = f.getNom() == null ? "" : f.getNom().trim();
        if (nom.isEmpty()) {
            throw new RegleException("Le titre de la tâche est obligatoire.");
        }
        if (nom.length() > 100) {
            throw new RegleException("Le titre ne doit pas dépasser 100 caractères.");
        }

        BigDecimal heures = enNombre(f.getHeuresEstimees());
        if (heures == null || heures.compareTo(BigDecimal.ZERO) < 0) {
            throw new RegleException("Les heures estimées doivent être un nombre positif ou nul.");
        }

        Tache parente = null;
        if (f.getIdParente() != null && !f.getIdParente().isBlank()) {
            parente = trouver(enId(f.getIdParente(), "tâche parente"));
            if (!parente.getProjet().getIdProjet().equals(projet.getIdProjet())) {
                throw new RegleException("La tâche parente doit appartenir au même projet.");
            }
            if (t.getIdTache() != null && creeraitUnCycle(t, parente)) {
                throw new RegleException("Une tâche ne peut pas être sa propre sous-tâche.");
            }
        }

        List<Long> voulus = f.getEmployes() == null
                ? List.of()
                : f.getEmployes().stream().filter(Objects::nonNull).distinct().toList();

        verifierVivierParent(parente, voulus);
        verifierDescendance(t, voulus);
        verifierEnveloppe(t, parente, heures);

        t.setProjet(projet);
        t.setTacheParente(parente);
        t.setNomTache(nom);
        t.setDescription(f.getDescription() == null ? "" : f.getDescription().trim());
        t.setHeuresEstimees(heures);
        t.setStatutTache(enStatut(f.getStatut()));

        synchroniserAffectations(t, voulus);
    }

    /**
     * L'enveloppe d'une tâche couvre ses sous-tâches, plus le travail propre du
     * parent. Une enveloppe plus petite que ses enfants n'a pas de sens : le
     * pourcentage d'avancement dépasserait 100 %, et le parent devrait du travail
     * qu'il ne porte pas.
     *
     * Contrainte de planification uniquement. La saisie des heures réelles n'est
     * jamais bornée par l'estimation : dépasser son estimé est le fait normal que
     * US-12 sert précisément à mesurer.
     */
    private void verifierEnveloppe(Tache t, Tache parente, BigDecimal heures) {
        if (parente != null) {
            BigDecimal fratrie = parente.getSousTaches().stream()
                    .filter(s -> t.getIdTache() == null || !t.getIdTache().equals(s.getIdTache()))
                    .map(Tache::getHeuresEstimees)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal enveloppe = parente.getHeuresEstimees() == null
                    ? BigDecimal.ZERO
                    : parente.getHeuresEstimees();
            BigDecimal apres = fratrie.add(heures);
            if (apres.compareTo(enveloppe) > 0) {
                throw new RegleException("Les sous-tâches de « " + parente.getNomTache()
                        + " » totaliseraient " + enHeures(apres) + " pour une enveloppe de "
                        + enHeures(enveloppe) + ". Augmentez l'enveloppe de la tâche parente, "
                        + "ou réduisez cette estimation.");
            }
        }

        BigDecimal enfants = t.getSousTaches().stream()
                .map(Tache::getHeuresEstimees)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (enfants.compareTo(heures) > 0) {
            throw new RegleException("Les sous-tâches de cette tâche totalisent " + enHeures(enfants)
                    + " : son enveloppe ne peut pas descendre en dessous.");
        }
    }

    private String enHeures(BigDecimal valeur) {
        return valeur.setScale(1, RoundingMode.HALF_UP).toPlainString() + " h";
    }

    /**
     * US-03 : les employés d'une sous-tâche se prennent parmi ceux de la tâche parente.
     * Une parente sans équipe ne restreint rien : le vivier n'est pas encore défini.
     */
    private void verifierVivierParent(Tache parente, List<Long> voulus) {
        if (parente == null) {
            return;
        }
        List<Long> vivier = parente.getAffectations().stream()
                .map(a -> a.getEmploye().getIdUtilisateur())
                .toList();
        if (vivier.isEmpty()) {
            return;
        }
        for (Long idEmploye : voulus) {
            if (!vivier.contains(idEmploye)) {
                String nom = utilisateurs.findById(idEmploye)
                        .map(Utilisateur::getNomComplet)
                        .orElse("Cet employé");
                throw new RegleException(nom + " n'est pas affecté à la tâche parente « "
                        + parente.getNomTache() + " ». Ajoutez-le d'abord à la tâche parente.");
            }
        }
    }

    /**
     * Symétrique de la règle ci-dessus : on ne retire pas quelqu'un d'une tâche
     * tant qu'il travaille sur l'une de ses sous-tâches. Vider entièrement une tâche
     * reste permis, puisqu'une tâche sans équipe ne restreint plus sa descendance.
     */
    private void verifierDescendance(Tache t, List<Long> voulus) {
        if (voulus.isEmpty()) {
            return;
        }
        for (Tache sousTache : t.getSousTaches()) {
            for (Affectation affectation : sousTache.getAffectations()) {
                Long idEmploye = affectation.getEmploye().getIdUtilisateur();
                if (!voulus.contains(idEmploye)) {
                    throw new RegleException(affectation.getEmploye().getNomComplet()
                            + " est affecté à la sous-tâche « " + sousTache.getNomTache()
                            + " ». Retirez-l'en d'abord.");
                }
            }
        }
    }

    /**
     * US-03 : aligne les affectations sur les cases cochées.
     * On ne touche pas aux affectations déjà en place : les recréer à l'identique
     * ferait passer un INSERT avant le DELETE correspondant et violerait
     * la contrainte d'unicité uq_affectation.
     */
    private void synchroniserAffectations(Tache t, List<Long> voulus) {
        // 1. retirer les employés décochés
        t.getAffectations().removeIf(a -> !voulus.contains(a.getEmploye().getIdUtilisateur()));

        // 2. ajouter uniquement les employés nouvellement cochés
        for (Long idEmploye : voulus) {
            boolean dejaAffecte = t.getAffectations().stream()
                    .anyMatch(a -> a.getEmploye().getIdUtilisateur().equals(idEmploye));
            if (dejaAffecte) {
                continue;
            }
            Utilisateur employe = utilisateurs.findById(idEmploye)
                    .orElseThrow(() -> new RegleException("Employé introuvable."));
            if (!(employe instanceof Employe)) {
                throw new RegleException("Seul un employé peut être affecté à une tâche.");
            }
            t.getAffectations().add(new Affectation(t, employe));
        }
    }

    /** Empêche de rattacher une tâche sous l'une de ses propres descendantes. */
    private boolean creeraitUnCycle(Tache tache, Tache candidate) {
        Tache courante = candidate;
        while (courante != null) {
            if (courante.getIdTache().equals(tache.getIdTache())) {
                return true;
            }
            courante = courante.getTacheParente();
        }
        return false;
    }

    private StatutTache enStatut(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return StatutTache.BACKLOG;
        }
        try {
            return StatutTache.valueOf(valeur);
        } catch (IllegalArgumentException e) {
            throw new RegleException("Statut de tâche inconnu.");
        }
    }

    private BigDecimal enNombre(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return new BigDecimal(valeur.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new RegleException("Les heures estimées doivent être un nombre.");
        }
    }

    private Long enId(String valeur, String quoi) {
        if (valeur == null || valeur.isBlank()) {
            throw new RegleException("Le " + quoi + " est obligatoire.");
        }
        try {
            return Long.valueOf(valeur.trim());
        } catch (NumberFormatException e) {
            throw new RegleException("Identifiant de " + quoi + " invalide.");
        }
    }
}