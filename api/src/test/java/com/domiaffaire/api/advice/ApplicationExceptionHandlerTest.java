package com.domiaffaire.api.advice;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.controllers.UserController;
import com.domiaffaire.api.controllers.VisitorsController;
import com.domiaffaire.api.dto.FaqDTO;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests du gestionnaire commun des erreurs (actions 20 et 1).
 * Les contrôleurs n'ont plus de try/catch : on vérifie que chaque exception donne
 * le même code HTTP qu'en v0 et le même corps {"message": "..."}.
 */
class ApplicationExceptionHandlerTest {

    private final ApplicationExceptionHandler handler = new ApplicationExceptionHandler();
    private FaqService faqService;
    private CompteService compteService;
    private ControleProprietaire controle;
    private MockMvc mvc;

    @BeforeEach
    void preparer() {
        faqService = mock(FaqService.class);
        compteService = mock(CompteService.class);
        controle = mock(ControleProprietaire.class);
        mvc = MockMvcBuilders
                .standaloneSetup(new VisitorsController(mock(DocumentService.class), faqService, mock(PackService.class)),
                        new UserController(controle, mock(BlogService.class), mock(BlogUtilisateurService.class),
                                mock(ChatService.class), compteService, mock(ReservationServiceImpl.class),
                                mock(SalleService.class), mock(ExportCsvService.class)))
                .setControllerAdvice(handler)
                .build();
    }

    @Test
    void ressourceTrouveeRenvoie200() throws Exception {
        FaqDTO faq = new FaqDTO();
        faq.setId("f1");
        faq.setQuestion("Question ?");
        when(faqService.getFaqById("f1")).thenReturn(faq);

        mvc.perform(get("/api/visitors/faqs/f1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.question").value("Question ?"));
    }

    @Test
    void ressourceIntrouvableRenvoie404AvecMessage() throws Exception {
        when(faqService.getFaqById("inconnue")).thenThrow(new FaqNotFoundException("Faq not found"));

        mvc.perform(get("/api/visitors/faqs/inconnue"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Faq not found"));
    }

    @Test
    void controleProprietaireToujoursApplique() throws Exception {
        when(controle.estMonEmail("b@test.tn")).thenReturn(false);

        mvc.perform(delete("/api/users/delete/b@test.tn"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(AccesRefuseException.MESSAGE));
        verify(compteService, never()).deleteAccount("b@test.tn");
    }

    @Test
    void proprietaireSupprimeSonCompte() throws Exception {
        when(controle.estMonEmail("a@test.tn")).thenReturn(true);

        mvc.perform(delete("/api/users/delete/a@test.tn"))
                .andExpect(status().isOk());
        verify(compteService).deleteAccount("a@test.tn");
    }

    @Test
    void erreursDeRequeteRenvoient400() {
        verifier(handler.requeteInvalide(new WrongPasswordException("Wrong password")),
                HttpStatus.BAD_REQUEST, "Wrong password");
        verifier(handler.requeteInvalide(new RequeteInvalideException("Error: Only images files are allowed")),
                HttpStatus.BAD_REQUEST, "Error: Only images files are allowed");
    }

    @Test
    void authentificationRefuseeRenvoie401() {
        verifier(handler.authentificationRefusee(new AuthentificationRefuseeException("Account is not enabled")),
                HttpStatus.UNAUTHORIZED, "Account is not enabled");
        verifier(handler.identifiantsInvalides(), HttpStatus.UNAUTHORIZED, "Invalid username or password.");
    }

    @Test
    void accesRefuseRenvoie403() {
        verifier(handler.accesRefuse(new AccesRefuseException()), HttpStatus.FORBIDDEN, AccesRefuseException.MESSAGE);
    }

    @Test
    void listeVideRenvoie204SansCorps() {
        ResponseEntity<Void> reponse = handler.aucunContenu();
        assertEquals(HttpStatus.NO_CONTENT, reponse.getStatusCode());
        assertNull(reponse.getBody());
    }

    /** Action 4 : même réponse 500 qu'avant, et la cause est maintenant écrite dans le journal de l'API. */
    @Test
    @ExtendWith(OutputCaptureExtension.class)
    void fichierIllisibleRenvoie500EtJournaliseLaCause(CapturedOutput journal) {
        verifier(handler.fichierIllisible(new IOException("disque plein")),
                HttpStatus.INTERNAL_SERVER_ERROR, "Failed to process file.");
        assertTrue(journal.getOut().contains("ERROR"), "niveau ERROR attendu dans le journal");
        assertTrue(journal.getOut().contains("Lecture d'un fichier envoy"), "message du journal attendu");
        assertTrue(journal.getOut().contains("java.io.IOException: disque plein"), "cause et pile d'appels attendues");
    }

    @Test
    void introuvableRenvoie404() {
        verifier(handler.introuvable(new UserNotFoundException("User not found")), HttpStatus.NOT_FOUND, "User not found");
    }

    private static void verifier(ResponseEntity<Map<String, String>> reponse, HttpStatus code, String message) {
        assertEquals(code, reponse.getStatusCode());
        assertEquals(message, reponse.getBody().get("message"));
    }
}
