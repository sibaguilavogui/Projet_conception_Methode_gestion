package com.laginc.gestion.depot;

import com.laginc.gestion.modele.FeuilleTemps;
import com.laginc.gestion.modele.StatutFeuille;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table FEUILLE_TEMPS. */
public interface FeuilleTempsDepot extends JpaRepository<FeuilleTemps, Long> {

    Optional<FeuilleTemps> findByEmployeIdUtilisateurAndProjetIdProjetAndSemaineDebut(
            Long idEmploye, Long idProjet, LocalDate semaineDebut);

    List<FeuilleTemps> findByEmployeIdUtilisateurOrderBySemaineDebutDesc(Long idEmploye);

    List<FeuilleTemps> findByStatutFeuilleOrderByDateSoumissionAsc(StatutFeuille statutFeuille);
}