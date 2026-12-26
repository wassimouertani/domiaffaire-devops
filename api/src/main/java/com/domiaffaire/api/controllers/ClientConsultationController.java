package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.ChatService;
import com.domiaffaire.api.services.ConsultationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.domiaffaire.api.entities.Message;
import java.util.List;

/** Client : demandes de consultation et discussions avec le comptable. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clients")
@CrossOrigin(origins = "http://localhost:4200")
public class ClientConsultationController {
    private final ControleProprietaire controle;
    private final ChatService chatService;
    private final ConsultationService consultationService;

    @PostMapping("/consultion-request")
    public ResponseEntity<ConsultationRequestDTO> addConsultationRequest(@RequestBody @Valid ConsultationPostRequest consultationPostRequest) throws ExceptionMetier {
        return ResponseEntity.ok().body(consultationService.addConsultationRequest(consultationPostRequest));
    }

    @DeleteMapping("/consultion-request/{id}")
    public ResponseEntity<String> cancelConsultationRequest(@PathVariable String id) throws ExceptionMetier {
        if (!controle.consultationEnvoyeeParMoi(id)) {
            throw new AccesRefuseException();
        }
        consultationService.cancelConsultationRequest(id);
        return ResponseEntity.ok().body("{\"message\": \"Consultation request has been canceled successfully\"}");
    }

    @GetMapping("/all-client-consultation-request")
    public ResponseEntity<List<ConsultationRequestDTO>> findAllConsultationRequestsByClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(consultationService.findAllConsultationsByClient());
    }

    @GetMapping("/all-chats")
    public ResponseEntity<List<ChatDTO>> findAllChatsForAuthenticatedClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(chatService.getAllChatsByAuthenticatedUserClient());
    }

    @GetMapping("/chat/messages/{id}")
    public ResponseEntity<List<Message>> findChatMessages(@PathVariable String id) {
        return ResponseEntity.ok().body(chatService.getAllMessagesByChat(id));
    }
}
