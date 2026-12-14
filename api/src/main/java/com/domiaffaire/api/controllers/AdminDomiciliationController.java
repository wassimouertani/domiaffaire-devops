package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.Fichiers;
import com.domiaffaire.api.services.ContratService;
import com.domiaffaire.api.services.DomiciliationService;
import com.domiaffaire.api.services.ReponseAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Administration : demandes de domiciliation, réponse au client et prix. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminDomiciliationController {
    private final ContratService contratService;
    private final DomiciliationService domiciliationService;
    private final ReponseAdminService reponseAdminService;

    @GetMapping("/domiciliation-requests")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequests() throws ExceptionMetier {
        return ResponseEntity.ok().body(domiciliationService.findAllDomiciliationRequests());
    }

    @GetMapping("/domiciliation-requests/in-progress")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsInProgress() {
        return ResponseEntity.ok().body(domiciliationService.findAllDomiciliationRequestsInProcess());
    }

    @GetMapping("/domiciliation-requests/accepted")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsAccepted() {
        return ResponseEntity.ok().body(domiciliationService.findAllDomiciliationRequestsAccepted());
    }

    @GetMapping("/domiciliation-requests/rejected")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsRejected() {
        return ResponseEntity.ok().body(domiciliationService.findAllDomiciliationRequestsRejected());
    }

    @GetMapping("/domiciliation-requests/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findDomiciliationRequestById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(domiciliationService.getDomiciliationRequestById(id));
    }

    @PostMapping("/domiciliation-requests/response-admin/accept/{id}")
    public ResponseEntity<String> acceptDomiciliationRequest(@RequestParam("draftContract") MultipartFile draftContract,
                                                        @PathVariable String id) throws IOException, ExceptionMetier {
        Fichiers.exigerDocument(draftContract);
        String message = reponseAdminService.acceptDomiciliationRequestAdmin(id,draftContract);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @PostMapping("/domiciliation-requests/add-patente/{id}")
    public ResponseEntity<String> addPatente(@RequestParam("patente") MultipartFile patente,
                                                        @PathVariable String id) throws IOException, ExceptionMetier {
        Fichiers.exigerDocument(patente);
        String message = reponseAdminService.addPatenteFileToDomiciliation(id,patente);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @PostMapping("/domiciliation-requests/add-contract/{id}")
    public ResponseEntity<String> addContract(@RequestParam("contract") MultipartFile contract,
                                        @PathVariable String id) throws IOException, ExceptionMetier {
        Fichiers.exigerDocument(contract);
        String message = reponseAdminService.addContractFileToDomiciliation(id,contract);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @PostMapping("/domiciliation-requests/add-existence-declaration/{id}")
    public ResponseEntity<String> addExistenceDeclaration(@RequestParam("ed") MultipartFile ed,
                                         @PathVariable String id) throws IOException, ExceptionMetier {
        Fichiers.exigerDocument(ed);
        String message = reponseAdminService.addExistenceDeclaration(id,ed);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @GetMapping("/response-admin/{id}")
    public ResponseEntity<ResponseDomiAdminDTO> getResponseAdminById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(reponseAdminService.getResponseDomiAdminById(id));
    }

    @PostMapping("/domiciliation-requests/response-admin/reject/{id}")
    public ResponseEntity<String> rejectDomiciliationRequest(@PathVariable String id) throws ExceptionMetier {
            String message = reponseAdminService.rejectDomiciliationRequestAdmin(id);
        return ResponseEntity.ok().body("{\"message\":\""+message+ "\"}");
    }

    @GetMapping("/domiciliation-request/client-response/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findClientResponse(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(domiciliationService.getDomiciliationRequestById(id));
    }

    @PutMapping("/domiciliation-request/deadline/change-price/{id}")
    public ResponseEntity<String> updateDomiciliationPrice(@PathVariable String id, @RequestBody @Valid UpdateNetPayableRequest updateNetPayableRequest) throws ExceptionMetier {
        return ResponseEntity.ok().body("{\"message\":\"" + contratService.updateNetPayable(id,updateNetPayableRequest) + "\"}");
    }

    @GetMapping("/domiciliations-documents")
    public List<DomiciliationRequestDTO> findAllDomiciliationDocuments(){
        return domiciliationService.findAllDomiciliationDocuments();
    }
}
