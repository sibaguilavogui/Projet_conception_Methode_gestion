package com.laginc.gestion.service;

import com.laginc.gestion.depot.ProjetDepot;
import com.laginc.gestion.depot.TacheDepot;
import com.laginc.gestion.depot.UtilisateurDepot;
import com.laginc.gestion.modele.GestionnaireProjet;
import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import com.laginc.gestion.modele.StatutTache;
import com.laginc.gestion.modele.Tache;
import com.laginc.gestion.modele.Utilisateur;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Modèles de projets : un squelette de tâches réutilisable.
 * Un modèle naît toujours d'une copie, jamais d'une bascule : basculer un projet
 * existant le sortirait des listes et emporterait ses heures avec lui.
 */
@Service
public class ServiceModele {

    private final ProjetDepot projets;
    private final TacheDepot taches;
    private final UtilisateurDepot utilisateurs;

    public ServiceModele(ProjetDepot projets, TacheDepot taches, UtilisateurDepot utilisateurs) {
        this.projets = projets;
        this.taches = taches;
        this.utilisateurs = utilisateurs;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public List<Projet> lister() {
        return projets.findAllByOrderByCodeProjetAsc().stream()
                .filter(Projet::isEstTemplate)
                .toList();
    }

    @Transactional(readOnly = true)
    public Projet trouver(Long id) {
        Projet p = projets.findById(id)
                .orElseThrow(() -> new RegleException("Ce modèle n'existe pas."));
        if (!p.isEstTemplate()) {
            throw new RegleException("Ce projet n'est pas un modèle.");
        }
        return p;
    }

    /** Nombre de tâches d'un modèle, pour l'affichage de la liste. */
    @Transactional(readOnly = true)
    public int compterTaches(Long idProjet) {
        return taches.findByProjetIdProjetOrderByIdTacheAsc(idProjet).size();
    }

    /** Somme des enveloppes des tâches racines : le poids réel du modèle. */
    @Transactional(readOnly = true)
    public BigDecimal heuresRacines(Long idProjet) {
        BigDecimal total = BigDecimal.ZERO;
        for (Tache t : taches.findByProjetIdProjetOrderByIdTacheAsc(idProjet)) {
            if (t.isRacine() && t.getHeuresEstimees() != null) {
                total = total.add(t.getHeuresEstimees());
            }
        }
        return total;
    }

    // ------------------------------------------------------------------ écriture

    /** Première porte d'entrée : figer un projet existant en modèle, sans y toucher. */
    @Transactional
    public Projet enregistrerCommeModele(Long idSource, Long idConnecte) {
        Projet source = projets.findById(idSource)
                .orElseThrow(() -> new RegleException("Ce projet n'existe pas."));
        if (!gestionnaire(idConnecte).peutModifier(source)) {
            throw new RegleException("Vous ne pouvez faire un modèle que de vos propres projets.");
        }
        if (source.isEstTemplate()) {
            throw new RegleException("Ce projet est déjà un modèle.");
        }
        if (taches.findByProjetIdProjetOrderByIdTacheAsc(idSource).isEmpty()) {
            throw new RegleException("Un projet sans tâche ne ferait pas un modèle utile.");
        }

        return copier(source, codeLibre(source.getCodeProjet()),
                source.getTitre() + " (modèle)", true, null, gestionnaire(idConnecte));
    }

    /** Seconde porte d'entrée : démarrer un vrai projet depuis un modèle. */
    @Transactional
    public Projet creerDepuisModele(Long idModele, String code, String titre,
                                    String dateEcheance, Long idConnecte) {
        Projet modele = trouver(idModele);

        String nouveauCode = texte(code).toUpperCase(Locale.ROOT);
        if (nouveauCode.isEmpty()) {
            throw new RegleException("Le code du projet est obligatoire.");
        }
        if (nouveauCode.length() > 20) {
            throw new RegleException("Le code ne doit pas dépasser 20 caractères.");
        }
        if (projets.existsByCodeProjetIgnoreCase(nouveauCode)) {
            throw new RegleException("Ce code de projet est déjà utilisé.");
        }

        String nouveauTitre = texte(titre);
        if (nouveauTitre.isEmpty()) {
            throw new RegleException("Le nom du projet est obligatoire.");
        }

        LocalDate echeance = enDate(dateEcheance);
        if (echeance == null) {
            throw new RegleException("La date d'échéance est obligatoire.");
        }
        if (!echeance.isAfter(LocalDate.now())) {
            throw new RegleException("L'échéance doit être postérieure à aujourd'hui.");
        }

        return copier(modele, nouveauCode, nouveauTitre, false, echeance, gestionnaire(idConnecte));
    }

    /**
     * US-16 : la confirmation stricte est revérifiée ici et pas seulement dans
     * la fenêtre du navigateur — ENF-05, masquer ou bloquer un bouton ne suffit pas.
     */
    @Transactional
    public String supprimer(Long idModele, String confirmation, Long idConnecte) {
        Projet modele = trouver(idModele);
        if (!gestionnaire(idConnecte).peutModifier(modele)) {
            throw new RegleException("Vous ne pouvez supprimer que vos propres modèles.");
        }
        String code = modele.getCodeProjet();

        String saisi = confirmation == null ? "" : confirmation.trim();
        if (!saisi.equalsIgnoreCase(code)) {
            throw new RegleException("Suppression annulée : le code saisi ne correspond pas à « "
                    + code + " ».");
        }

        List<Tache> arbre = taches.findByProjetIdProjetOrderByIdTacheAsc(idModele);
        // les plus profondes d'abord, sinon la clé id_tache_parente bloque
        arbre.sort((a, b) -> Integer.compare(b.getNiveau(), a.getNiveau()));
        taches.deleteAll(arbre);
        taches.flush();
        projets.delete(modele);
        return code;
    }

    // ------------------------------------------------------------------ copie

    /**
     * Ce qui se copie : titre, description, budget et tout l'arbre des tâches
     * avec leurs heures. Ce qui ne se copie pas : affectations, statuts de tâches,
     * dates et heures saisies. Un modèle est un squelette, pas un fantôme.
     */
    private Projet copier(Projet source, String code, String titre, boolean modele,
                          LocalDate echeance, Utilisateur gestionnaire) {
        Projet p = new Projet();
        p.setCodeProjet(code);
        p.setTitre(titre.length() > 100 ? titre.substring(0, 100) : titre);
        p.setDescription(source.getDescription());
        p.setHeuresEstimeesTotales(source.getHeuresEstimeesTotales());
        p.setStatutProjet(StatutProjet.EN_ATTENTE);
        p.setEstTemplate(modele);
        p.setDateDebut(LocalDate.now());
        p.setDateEcheance(echeance);
        p.setGestionnaire(gestionnaire);

        Projet cible = projets.saveAndFlush(p);

        for (Tache racine : taches.findByProjetIdProjetOrderByIdTacheAsc(source.getIdProjet())) {
            if (racine.isRacine()) {
                copierSousArbre(racine, cible, null);
            }
        }
        return cible;
    }

    private void copierSousArbre(Tache source, Projet cible, Tache parente) {
        Tache copie = new Tache();
        copie.setProjet(cible);
        copie.setTacheParente(parente);
        copie.setNomTache(source.getNomTache());
        copie.setDescription(source.getDescription());
        copie.setHeuresEstimees(source.getHeuresEstimees());
        copie.setStatutTache(StatutTache.BACKLOG);

        Tache enregistree = taches.saveAndFlush(copie);
        for (Tache enfant : source.getSousTaches()) {
            copierSousArbre(enfant, cible, enregistree);
        }
    }

    // ------------------------------------------------------------------ outils

    private Utilisateur gestionnaire(Long idConnecte) {
        Utilisateur u = utilisateurs.findById(idConnecte)
                .orElseThrow(() -> new RegleException("Gestionnaire introuvable."));
        if (!(u instanceof GestionnaireProjet)) {
            throw new RegleException("Seul un gestionnaire de projet peut faire cette opération.");
        }
        return u;
    }

    /** PRJ-002 donne PRJ-002-MOD, puis PRJ-002-MOD2 si le premier est pris. */
    private String codeLibre(String base) {
        String code = tronquer(base + "-MOD");
        int n = 2;
        while (projets.existsByCodeProjetIgnoreCase(code)) {
            code = tronquer(base + "-MOD" + n);
            n++;
        }
        return code;
    }

    private String tronquer(String code) {
        return code.length() > 20 ? code.substring(code.length() - 20) : code;
    }

    private LocalDate enDate(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valeur.trim());
        } catch (DateTimeParseException e) {
            throw new RegleException("La date d'échéance n'est pas valide.");
        }
    }

    private String texte(String s) {
        return s == null ? "" : s.trim();
    }
}