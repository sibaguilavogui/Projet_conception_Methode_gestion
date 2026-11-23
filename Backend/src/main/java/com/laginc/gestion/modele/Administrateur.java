package com.laginc.gestion.modele;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

/** Gère les comptes et les rôles (US-19). */
@Entity
@DiscriminatorValue("" + Role.ID_ADMIN)
public class Administrateur extends Utilisateur {

    @Override
    public String getCodeRole() { return "ADMIN"; }

    @Override
    public String getLibelleRole() { return "Administrateur"; }

    @Override
    public String getPageAccueil() { return "/admin/tableau-bord"; }

    @Override
    public String getRoleCss() { return "role-admin"; }
}
