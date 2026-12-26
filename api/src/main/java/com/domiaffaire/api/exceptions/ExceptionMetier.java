package com.domiaffaire.api.exceptions;

/**
 * Parent des exceptions métier de l'API. Les contrôleurs déclarent seulement « throws ExceptionMetier » :
 * chaque exception reste traduite par ApplicationExceptionHandler avec son propre code HTTP.
 */
public abstract class ExceptionMetier extends Exception {
    protected ExceptionMetier(String message) {
        super(message);
    }
}
