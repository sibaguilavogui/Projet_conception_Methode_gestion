package com.laginc.gestion.config;

import com.laginc.gestion.service.ServiceUtilisateur;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/**
 * Au premier démarrage, la base est vide : on crée un administrateur
 * pour pouvoir se connecter et créer les autres comptes.
 */
@Component
public class DonneesInitiales implements CommandLineRunner {

    private static final Logger LOG = LoggerFactory.getLogger(DonneesInitiales.class);

    private final ServiceUtilisateur service;
    private final String courriel;
    private final String motDePasse;

    public DonneesInitiales(ServiceUtilisateur service,
                            @Value("${laginc.admin.courriel:admin@laginc.com}") String courriel,
                            @Value("${laginc.admin.mot-de-passe:Admin123!}") String motDePasse) {
        this.service = service;
        this.courriel = courriel;
        this.motDePasse = motDePasse;
    }

    @Override
    public void run(String... args) {
        if (service.creerAdministrateurInitial(courriel, motDePasse)) {
            LOG.info("Administrateur initial créé : {} (mot de passe : {}). Changez-le après la première connexion.",
                    courriel, motDePasse);
        }
    }
}
