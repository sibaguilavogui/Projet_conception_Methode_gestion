package com.laginc.gestion.depot;

import com.laginc.gestion.modele.SaisieTemps;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Accès à la table SAISIE_TEMPS. */
public interface SaisieTempsDepot extends JpaRepository<SaisieTemps, Long> {

    List<SaisieTemps> findByTacheIdTache(Long idTache);

    /** US-12 : heures réellement déclarées sur une tâche. */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.idTache = :idTache")
    BigDecimal totalHeuresTache(@Param("idTache") Long idTache);

    /** US-12 : heures réellement déclarées sur l'ensemble des tâches d'un projet. */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.tache.projet.idProjet = :idProjet")
    BigDecimal totalHeuresProjet(@Param("idProjet") Long idProjet);

    /**
     * US-08 : heures déclarées par un employé sur une journée, tous projets confondus.
     * C'est cette somme que plafonnent les 16 h, pas celle d'une seule feuille.
     */
    @Query("select coalesce(sum(s.heuresTravaillees), 0) from SaisieTemps s "
            + "where s.feuille.employe.idUtilisateur = :idEmploye and s.dateSaisie = :jour")
    BigDecimal totalHeuresJour(@Param("idEmploye") Long idEmploye, @Param("jour") LocalDate jour);

    /** US-12 : heures déclarées par tâche, pour toutes les tâches d'un projet : [idTache, total]. */
    @Query("select s.tache.idTache, sum(s.heuresTravaillees) from SaisieTemps s "
            + "where s.tache.projet.idProjet = :idProjet group by s.tache.idTache")
    List<Object[]> heuresParTacheDuProjet(@Param("idProjet") Long idProjet);
}