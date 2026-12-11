package com.laginc.gestion.depot;

import com.laginc.gestion.modele.SaisieTemps;
import com.laginc.gestion.modele.StatutApprobation;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Accès à la table SAISIE_TEMPS. */
public interface SaisieTempsDepot extends JpaRepository<SaisieTemps, Long> {

    List<SaisieTemps> findByTacheIdTache(Long idTache);

    /** US-06 : un projet qui porte des heures ne se supprime plus. */
    long countByTacheProjetIdProjet(Long idProjet);

    /** Toutes les heures déclarées sur une tâche, approuvées ou non. */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.idTache = :idTache")
    BigDecimal totalHeuresTache(@Param("idTache") Long idTache);

    /** Toutes les heures déclarées sur un projet, approuvées ou non. */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.projet.idProjet = :idProjet")
    BigDecimal totalHeuresProjet(@Param("idProjet") Long idProjet);

    /**
     * US-12 : heures d'une tâche dont le gestionnaire du projet a validé la feuille.
     * C'est ce chiffre-là qui fait foi ; le reste est encore en attente.
     */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.idTache = :idTache "
            + "and exists (select a from ApprobationProjet a "
            + "            where a.feuille = s.feuille and a.projet = s.tache.projet "
            + "            and a.statutApprobation = :statut)")
    BigDecimal totalApprouveTache(@Param("idTache") Long idTache,
                                  @Param("statut") StatutApprobation statut);

    /** US-12 : idem pour un projet entier. */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.projet.idProjet = :idProjet "
            + "and exists (select a from ApprobationProjet a "
            + "            where a.feuille = s.feuille and a.projet = s.tache.projet "
            + "            and a.statutApprobation = :statut)")
    BigDecimal totalApprouveProjet(@Param("idProjet") Long idProjet,
                                   @Param("statut") StatutApprobation statut);

    /**
     * US-08 : heures déclarées par un employé sur une journée, tous projets confondus.
     * C'est cette somme que plafonnent les 16 h, pas celle d'une seule feuille.
     */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.feuille.employe.idUtilisateur = :idEmploye and s.dateSaisie = :jour")
    BigDecimal totalHeuresJour(@Param("idEmploye") Long idEmploye, @Param("jour") LocalDate jour);
}