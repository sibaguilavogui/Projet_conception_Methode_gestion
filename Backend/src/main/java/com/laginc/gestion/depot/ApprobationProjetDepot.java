package com.laginc.gestion.depot;

import com.laginc.gestion.modele.ApprobationProjet;
import com.laginc.gestion.modele.StatutApprobation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApprobationProjetDepot extends JpaRepository<ApprobationProjet, Long> {

    /** Les décisions attachées à un projet, pour pouvoir le supprimer proprement. */
    List<ApprobationProjet> findByProjetIdProjet(Long idProjet);

    /** US-17 : ce qui attend la décision de ce gestionnaire, sur ses projets à lui. */
    @Query("select a from ApprobationProjet a "
            + "where a.statutApprobation = :statut "
            + "and a.projet.gestionnaire.idUtilisateur = :idGestionnaire "
            + "order by a.feuille.dateSoumission asc")
    List<ApprobationProjet> parStatutEtGestionnaire(@Param("statut") StatutApprobation statut,
                                                    @Param("idGestionnaire") Long idGestionnaire);
}