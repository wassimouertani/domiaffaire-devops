package com.domiaffaire.api.exceptions;

/** Connexion refusée (compte inconnu ou désactivé) : réponse 401. */
public class AuthentificationRefuseeException extends RuntimeException {
    public AuthentificationRefuseeException(String message) {
        super(message);
    }
}
