package com.domiaffaire.api.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Règle du CIN de la demande de domiciliation (action 5) : exactement 8 chiffres, 0 en tête accepté, comme le
 * formulaire du client. Cas 4 de docs/mesures/v0/defauts/defaut-envoi-domiciliation-v0.md.
 */
class DomiciliationPostRequestTest {

    private static ValidatorFactory fabrique;
    private static Validator validateur;

    @BeforeAll
    static void creerValidateur() {
        fabrique = Validation.buildDefaultValidatorFactory();
        validateur = fabrique.getValidator();
    }

    @AfterAll
    static void fermerValidateur() {
        fabrique.close();
    }

    /** Erreurs de validation de la demande, sous la forme « champ : message ». */
    private static List<String> erreurs(String cin) {
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin(cin);
        return validateur.validate(demande).stream()
                .map((ConstraintViolation<DomiciliationPostRequest> v) -> v.getPropertyPath() + " : " + v.getMessage())
                .toList();
    }

    @ParameterizedTest
    @ValueSource(strings = {"01234567", "12345678", "00000000"})
    void cinDeHuitChiffresAccepte(String cin) {
        assertEquals(List.of(), erreurs(cin));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"1234567", "123456789", "abcdefgh", "1234567a", "", "-1234567", "|1234567"})
    void cinInvalideRefuseAvecUnSeulMessage(String cin) {
        assertEquals(List.of("cin : Invalid CIN"), erreurs(cin));
    }
}
