package com.laginc.gestion.depot;

import com.laginc.gestion.modele.Projet;
import com.laginc.gestion.modele.StatutProjet;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Accès à la table PROJET. */
public interface ProjetDepot extends JpaRepository<Projet, Long> {

    boolean existsByCodeProjetIgnoreCase(String codeProjet);

    boolean existsByCodeProjetIgnoreCaseAndIdProjetNot(String codeProjet, Long idProjet);

    List<Projet> findAllByOrderByCodeProjetAsc();

    long countByStatutProjet(StatutProjet statutProjet);

    long countByGestionnaireIdUtilisateur(Long idGestionnaire);

    /** US-15 : les modèles de projet. */
    List<Projet> findByEstTemplateTrueOrderByTitreAsc();
}