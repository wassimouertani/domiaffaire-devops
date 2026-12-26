package com.domiaffaire.api.exceptions;

/** La ressource appartient à un autre utilisateur : le gestionnaire commun répond 403. */
public class AccesRefuseException extends RuntimeException {
    public static final String MESSAGE = "Access denied: this resource belongs to another user";

    public AccesRefuseException() {
        super(MESSAGE);
    }
}
