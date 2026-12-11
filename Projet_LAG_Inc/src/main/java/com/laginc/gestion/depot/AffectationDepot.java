package com.laginc.gestion.depot;

import com.laginc.gestion.modele.Affectation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table AFFECTATION. */
public interface AffectationDepot extends JpaRepository<Affectation, Long> {

    List<Affectation> findByEmployeIdUtilisateur(Long idEmploye);
}