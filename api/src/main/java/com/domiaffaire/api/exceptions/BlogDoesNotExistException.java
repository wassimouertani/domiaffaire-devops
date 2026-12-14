package com.domiaffaire.api.exceptions;

public class BlogDoesNotExistException extends ExceptionMetier {
    public BlogDoesNotExistException(String message){
        super(message);
    }
}
