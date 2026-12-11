package com.laginc.gestion.service;

/** Erreur de validation : le message est affiché tel quel à l'utilisateur. */
public class RegleException extends RuntimeException {

    public RegleException(String message) {
        super(message);
    }
}
