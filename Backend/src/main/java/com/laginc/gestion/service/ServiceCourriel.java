package com.laginc.gestion.service;

import com.laginc.gestion.modele.Utilisateur;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * Envoi de courriels (sprint 3, point 4).
 * Le serveur d'envoi se configure dans application.properties (spring.mail.*).
 */
@Service
public class ServiceCourriel {

    private final ObjectProvider<JavaMailSender> expediteur;
    private final String adresseExpediteur;

    public ServiceCourriel(ObjectProvider<JavaMailSender> expediteur,
                           @Value("${spring.mail.username:}") String adresseExpediteur) {
        this.expediteur = expediteur;
        this.adresseExpediteur = adresseExpediteur;
    }

    public void envoyer(String destinataire, String sujet, String message) {
        JavaMailSender envoi = expediteur.getIfAvailable();
        if (envoi == null) {
            throw new RegleException("L'envoi de courriels n'est pas configuré (section « Courriel » de application.properties).");
        }
        SimpleMailMessage m = new SimpleMailMessage();
        if (!adresseExpediteur.isBlank()) {
            m.setFrom(adresseExpediteur);
        }
        m.setTo(destinataire);
        m.setSubject(sujet);
        m.setText(message);
        try {
            envoi.send(m);
        } catch (MailException e) {
            throw new RegleException("Le courriel n'a pas pu être envoyé : " + e.getMostSpecificCause().getMessage());
        }
    }

    /** Courriel d'information envoyé par le bouton de la page Utilisateurs. */
    public void envoyerInformationsCompte(Utilisateur u) {
        String texte = "Bonjour " + u.getPrenom() + ",\n\n"
                + "Votre compte sur l'application LAG Inc. est " + (u.isEstActif() ? "actif" : "désactivé") + ".\n"
                + "Courriel de connexion : " + u.getCourriel() + "\n"
                + "Rôle : " + u.getLibelleRole() + "\n\n"
                + "Pour toute question, communiquez avec l'administrateur.\n\n"
                + "— LAG Inc.";
        envoyer(u.getCourriel(), "Votre compte LAG Inc.", texte);
    }
}
