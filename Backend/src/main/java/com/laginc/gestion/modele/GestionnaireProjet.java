package com.laginc.gestion.modele;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Gère ses projets et approuve les feuilles de temps. */
@Entity
@DiscriminatorValue("" + Role.ID_GESTIONNAIRE)
public class GestionnaireProjet extends Utilisateur {

    @Override
    public String getCodeRole() { return "GESTIONNAIRE"; }

    @Override
    public String getLibelleRole() { return "Gestionnaire de projet"; }

    @Override
    public String getPageAccueil() { return "/gestionnaire/tableau-bord"; }

    @Override
    public String getRoleCss() { return "role-gestionnaire"; }

    /** US-06 : un gestionnaire ne modifie que les projets dont il répond. */
    @Override
    public boolean peutModifier(Projet projet) {
        return projet != null && projet.estGerePar(getIdUtilisateur());
    }

    /** US-17 : une feuille le concerne dès qu'elle touche l'un de ses projets. */
    @Override
    public boolean peutApprouver(FeuilleTemps feuille) {
        return feuille != null && feuille.getProjets().stream()
                .anyMatch(p -> p.estGerePar(getIdUtilisateur()));
    }
}
