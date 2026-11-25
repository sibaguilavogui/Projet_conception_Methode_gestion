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
}
