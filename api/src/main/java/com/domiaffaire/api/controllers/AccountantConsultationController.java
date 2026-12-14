package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.ChatService;
import com.domiaffaire.api.services.ConsultationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.ConsultationRequestDTO;
import com.domiaffaire.api.entities.Message;
import java.util.List;

/** Comptable : demandes de consultation et discussions avec les clients. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/accountants")
public class AccountantConsultationController {
    private final ControleProprietaire controle;
    private final ChatService chatService;
    private final ConsultationService consultationService;

    @PutMapping("/consultation-requests/accept/{id}")
    public ResponseEntity<ChatDTO> validateConsultatiionRequest(@PathVariable String id) throws ExceptionMetier {
        if (!controle.consultationLibreOuAMoi(id)) {
            throw new AccesRefuseException();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(consultationService.validateConsultationRequest(id));
    }

    @PutMapping("/consultation-requests/reject/{id}")
    public ResponseEntity<String> rejectConsultatiionRequest(@PathVariable String id) throws ExceptionMetier {
        if (!controle.consultationLibreOuAMoi(id)) {
            throw new AccesRefuseException();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"" + consultationService.rejectConsultationRequest(id) + "\"}");
    }

    @GetMapping("/consultation-requests")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequests() {
        return ResponseEntity.ok().body(consultationService.findAllConsultationRequests());
    }

    @GetMapping("/consultation-requests/accepted-or-rejected")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsAcceptedOrRejected() {
        return ResponseEntity.ok().body(consultationService.findAllConsultationsAcceptedOrRejected());
    }

    @GetMapping("/consultation-requests/in-progress")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsInProgress() {
        return ResponseEntity.ok().body(consultationService.findAllConsultationsInProgress());
    }

    @GetMapping("/consultation-requests/accepted")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsAccepted() {
        return ResponseEntity.ok().body(consultationService.findAllConsultationsAccepted());
    }

    @GetMapping("/consultation-requests/rejected")
    public ResponseEntity<List<ConsultationRequestDTO>> getAllConultationRequestsRejected() {
        return ResponseEntity.ok().body(consultationService.findAllConsultationsRejected());
    }

    @GetMapping("/all-chats")
    public ResponseEntity<List<ChatDTO>> findAllChatsForAuthenticatedClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(chatService.getAllChatsByAuthenticatedUserAccountant());
    }

    @GetMapping("/all-chats/{id}")
    public ResponseEntity<ChatDTO> findChatById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(chatService.getChatById(id));
    }

    @GetMapping("/chat/messages/{id}")
    public ResponseEntity<List<Message>> findChatMessages(@PathVariable String id) {
        return ResponseEntity.ok().body(chatService.getAllMessagesByChat(id));
    }
}
