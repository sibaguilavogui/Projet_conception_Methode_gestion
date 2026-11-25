package com.laginc.gestion.modele;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Saisit ses heures sur les tâches qui lui sont assignées. */
@Entity
@DiscriminatorValue("" + Role.ID_EMPLOYE)
public class Employe extends Utilisateur {

    @Override
    public String getCodeRole() { return "EMPLOYE"; }

    @Override
    public String getLibelleRole() { return "Employé"; }

    @Override
    public String getPageAccueil() { return "/employe/tableau-bord"; }

    @Override
    public String getRoleCss() { return "role-employe"; }
}
