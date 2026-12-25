package com.domiaffaire.api.advice;

import com.domiaffaire.api.exceptions.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * Gestionnaire commun des erreurs de l'API (action 20).
 * Les contrôleurs ne recopient plus de try/catch : chaque exception est traduite ici,
 * avec le même code HTTP qu'avant et le même corps {"message": "..."}.
 */
@Slf4j
@RestControllerAdvice
public class ApplicationExceptionHandler {

    @ResponseStatus(HttpStatus.BAD_REQUEST)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Map<String, String> handleInvalidArgument(MethodArgumentNotValidException ex){
        Map<String, String> errorMap = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(error ->
            errorMap.put(error.getField(), error.getDefaultMessage()));
        return errorMap;
    }

    /** Ressource introuvable (ou déjà enregistrée / pas enregistrée pour les blogs) : 404. */
    @ExceptionHandler({
            UserNotFoundException.class, BlogNotFoundException.class, BlogCategoryNotFoundException.class,
            BlogAlreadyExistsException.class, BlogDoesNotExistException.class, ChatNotFoundException.class,
            ConsultationRequestNotFoundException.class, DomiciliationRequestNotFoundException.class,
            DomiciliationNotFoundException.class, DeadlineNotFoundException.class, FaqNotFoundException.class,
            FileNotFoundException.class, PackNotFoundException.class, ReservationNotFoundException.class,
            ResponseAdminNotFoundException.class, RoomNotFoundException.class})
    public ResponseEntity<Map<String, String>> introuvable(Exception ex) {
        return message(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({WrongPasswordException.class, WrongCodeAccountantException.class, RequeteInvalideException.class})
    public ResponseEntity<Map<String, String>> requeteInvalide(Exception ex) {
        return message(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(AuthentificationRefuseeException.class)
    public ResponseEntity<Map<String, String>> authentificationRefusee(AuthentificationRefuseeException ex) {
        return message(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<Map<String, String>> identifiantsInvalides() {
        return message(HttpStatus.UNAUTHORIZED, "Invalid username or password.");
    }

    @ExceptionHandler(AccesRefuseException.class)
    public ResponseEntity<Map<String, String>> accesRefuse(AccesRefuseException ex) {
        return message(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    /** Liste vide : 204 sans corps, comme avant. */
    @ExceptionHandler(NoContentException.class)
    public ResponseEntity<Void> aucunContenu() {
        return ResponseEntity.noContent().build();
    }

    /**
     * Lecture d'un fichier envoyé impossible : 500, même réponse qu'avant.
     * La cause est journalisée avec sa pile d'appels (action 4, M3 Analysabilité) : sans ce log, la panne
     * n'était visible que par l'utilisateur.
     */
    @ExceptionHandler(IOException.class)
    public ResponseEntity<Map<String, String>> fichierIllisible(IOException ex) {
        log.error("Lecture d'un fichier envoyé impossible", ex);
        return message(HttpStatus.INTERNAL_SERVER_ERROR, "Failed to process file.");
    }

    private static ResponseEntity<Map<String, String>> message(HttpStatus statut, String texte) {
        Map<String, String> corps = new HashMap<>();
        corps.put("message", texte);
        return ResponseEntity.status(statut).body(corps);
    }
}
