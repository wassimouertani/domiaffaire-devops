package com.domiaffaire.api.exceptions;

/** Requête refusée par une règle métier (fichier non accepté, mise à jour impossible) : réponse 400. */
public class RequeteInvalideException extends RuntimeException {
    public RequeteInvalideException(String message) {
        super(message);
    }
}
