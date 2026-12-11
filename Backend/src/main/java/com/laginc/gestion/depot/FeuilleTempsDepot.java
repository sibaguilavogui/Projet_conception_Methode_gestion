package com.laginc.gestion.depot;

import com.laginc.gestion.modele.FeuilleTemps;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table FEUILLE_TEMPS. */
public interface FeuilleTempsDepot extends JpaRepository<FeuilleTemps, Long> {

    Optional<FeuilleTemps> findByEmployeIdUtilisateurAndSemaineDebut(Long idEmploye, LocalDate semaineDebut);

    List<FeuilleTemps> findByEmployeIdUtilisateurOrderBySemaineDebutDesc(Long idEmploye);
}