package com.laginc.gestion.depot;

import com.laginc.gestion.modele.StatutCompte;
import com.laginc.gestion.modele.Utilisateur;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Accès à la table UTILISATEUR. Spring Data écrit les requêtes à partir du nom des méthodes. */
public interface UtilisateurDepot extends JpaRepository<Utilisateur, Long> {

    Optional<Utilisateur> findByCourrielIgnoreCase(String courriel);

    boolean existsByCourrielIgnoreCase(String courriel);

    boolean existsByCourrielIgnoreCaseAndIdUtilisateurNot(String courriel, Long idUtilisateur);

    List<Utilisateur> findAllByOrderByNomAscPrenomAsc();

    long countByStatutCompte(StatutCompte statutCompte);

    @Query(value = "SELECT COUNT(*) FROM utilisateur WHERE id_role = :idRole", nativeQuery = true)
    long compterParRole(@Param("idRole") int idRole);

    /**
     * Change le rôle d'un utilisateur. JPA ne peut pas changer la classe d'un objet
     * (Employe -> GestionnaireProjet), on met donc directement la colonne à jour.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "UPDATE utilisateur SET id_role = :idRole WHERE id_utilisateur = :id", nativeQuery = true)
    int changerRole(@Param("id") Long id, @Param("idRole") int idRole);
}