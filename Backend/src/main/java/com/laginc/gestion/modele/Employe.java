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

    /** US-05 : l'employé consulte les projets, il n'en modifie aucun. */
    @Override
    public boolean peutModifier(Projet projet) {
        return false;
    }

    /** US-17 : l'employé remplit les feuilles de temps, il ne les approuve pas. */
    @Override
    public boolean peutApprouver(FeuilleTemps feuille) {
        return false;
    }
}
