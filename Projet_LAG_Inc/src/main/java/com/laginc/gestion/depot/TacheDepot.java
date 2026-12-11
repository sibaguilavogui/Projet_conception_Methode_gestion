package com.laginc.gestion.depot;

import com.laginc.gestion.modele.Tache;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table TACHE. */
public interface TacheDepot extends JpaRepository<Tache, Long> {

    List<Tache> findAllByOrderByIdTacheAsc();

    List<Tache> findByProjetIdProjetOrderByIdTacheAsc(Long idProjet);

    boolean existsByTacheParenteIdTache(Long idTacheParente);
}