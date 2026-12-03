package com.laginc.gestion.service;

import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.SaisieTempsDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.Affectation;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final SaisieTempsDepot saisies;

    public ServiceTache(TacheDepot depot, ProjetDepot projets, UtilisateurDepot utilisateurs,
                        SaisieTempsDepot saisies) {
        this.depot = depot;
        this.projets = projets;
        this.utilisateurs = utilisateurs;
        this.saisies = saisies;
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

    /**
     * US-11, US-12 : tâches d'un projet rangées en arbre, avec l'estimé et le réel.
     * Le réel d'une tâche additionne ses propres heures et celles de toute sa descendance.
     */
    @Transactional(readOnly = true)
    public List<LigneTache> arbre(Long idProjet) {
        Map<Long, BigDecimal> propres = new HashMap<>();
        for (Object[] ligne : saisies.heuresParTacheDuProjet(idProjet)) {
            propres.put(((Number) ligne[0]).longValue(), (BigDecimal) ligne[1]);
        }
        Map<Long, BigDecimal> cumul = new HashMap<>();
        List<LigneTache> lignes = new ArrayList<>();
        for (Tache t : tachesDuProjet(idProjet)) {
            lignes.add(new LigneTache(t, reelCumule(t, propres, cumul)));
        }
        return lignes;
    }

    private BigDecimal reelCumule(Tache t, Map<Long, BigDecimal> propres, Map<Long, BigDecimal> cumul) {
        BigDecimal deja = cumul.get(t.getIdTache());
        if (deja != null) {
            return deja;
        }
        BigDecimal total = propres.getOrDefault(t.getIdTache(), BigDecimal.ZERO);
        for (Tache enfant : t.getSousTaches()) {
            total = total.add(reelCumule(enfant, propres, cumul));
        }
        cumul.put(t.getIdTache(), total);
        return total;
    }

    /** US-03 : employés actifs, seuls candidats à une affectation. */
    @Transactional(readOnly = true)
    public List<Utilisateur> employesAssignables() {
        return utilisateurs.findAllByOrderByNomAscPrenomAsc().stream()
                .filter(u -> "EMPLOYE".equals(u.getCodeRole()))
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

    /** US-04, US-13 : changement de statut, par exemple en déplaçant la carte du Kanban. */
    @Transactional
    public Tache changerStatut(Long id, String statut, Long idConnecte) {
        Tache t = trouver(id);
        verifierProprietaire(t, idConnecte);
        if (statut == null || statut.isBlank()) {
            throw new RegleException("Statut de tâche manquant.");
        }
        t.setStatutTache(enStatut(statut));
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
        // ENF-05 : contrôle côté serveur, pas seulement en cachant un bouton
        if (!t.getProjet().estGerePar(idConnecte)) {
            throw new RegleException("Vous ne pouvez modifier que les tâches de vos propres projets.");
        }
    }

    /** Valide puis recopie les champs du formulaire dans la tâche. */
    private void remplir(Tache t, FormulaireTache f, Long idConnecte) {
        Projet projet = projets.findById(enId(f.getIdProjet(), "projet"))
                .orElseThrow(() -> new RegleException("Ce projet n'existe pas."));
        if (!projet.estGerePar(idConnecte)) {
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

        t.setProjet(projet);
        t.setTacheParente(parente);
        t.setNomTache(nom);
        t.setDescription(f.getDescription() == null ? "" : f.getDescription().trim());
        t.setHeuresEstimees(heures);
        t.setStatutTache(enStatut(f.getStatut()));

        synchroniserAffectations(t, f.getEmployes());
    }

    /**
     * US-03 : aligne les affectations sur les cases cochées.
     * On ne touche pas aux affectations déjà en place : les recréer à l'identique
     * ferait passer un INSERT avant le DELETE correspondant et violerait
     * la contrainte d'unicité uq_affectation.
     */
    private void synchroniserAffectations(Tache t, List<Long> idsEmployes) {
        List<Long> voulus = idsEmployes == null
                ? List.of()
                : idsEmployes.stream().filter(java.util.Objects::nonNull).distinct().toList();

        // Sprint 5 : une sous-tâche ne peut être confiée qu'à un employé déjà assigné à la tâche parente
        Tache parente = t.getTacheParente();
        if (parente != null) {
            for (Long idEmploye : voulus) {
                if (!parente.estAffecteA(idEmploye)) {
                    String nom = utilisateurs.findById(idEmploye).map(Utilisateur::getNomComplet).orElse("Cet employé");
                    throw new RegleException(nom + " n'est pas assigné à la tâche parente « "
                            + parente.getNomTache() + " ». Assignez-le d'abord à la tâche parente.");
                }
            }
        }

        // Retirer quelqu'un d'une tâche alors qu'il travaille encore sur une de ses sous-tâches
        // laisserait la sous-tâche dans un état interdit : on refuse.
        for (Affectation a : t.getAffectations()) {
            Long idEmploye = a.getEmploye().getIdUtilisateur();
            if (!voulus.contains(idEmploye)) {
                Tache sousTache = premiereSousTacheDe(t, idEmploye);
                if (sousTache != null) {
                    throw new RegleException(a.getEmploye().getNomComplet()
                            + " est encore assigné à la sous-tâche « " + sousTache.getNomTache()
                            + " ». Retirez-le d'abord de cette sous-tâche.");
                }
            }
        }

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
            if (!"EMPLOYE".equals(employe.getCodeRole())) {
                throw new RegleException("Seul un employé peut être affecté à une tâche.");
            }
            t.getAffectations().add(new Affectation(t, employe));
        }
    }

    /** Première sous-tâche (à n'importe quel niveau) où cet employé est encore assigné. */
    private Tache premiereSousTacheDe(Tache tache, Long idEmploye) {
        for (Tache enfant : tache.getSousTaches()) {
            if (enfant.estAffecteA(idEmploye)) {
                return enfant;
            }
            Tache plusBas = premiereSousTacheDe(enfant, idEmploye);
            if (plusBas != null) {
                return plusBas;
            }
        }
        return null;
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