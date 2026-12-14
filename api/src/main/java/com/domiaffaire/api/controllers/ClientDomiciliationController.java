package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.ContratService;
import com.domiaffaire.api.services.DomiciliationService;
import com.domiaffaire.api.services.PackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Client : demandes de domiciliation, contrat, échéances et packs. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clients")
@CrossOrigin(origins = "http://localhost:4200")
public class ClientDomiciliationController {
    private final ControleProprietaire controle;
    private final ContratService contratService;
    private final DomiciliationService domiciliationService;
    private final PackService packService;
    private final DeadlineServiceImpl deadlineService;

    @DeleteMapping("/domiciliation-request/{id}")
    public ResponseEntity<String> cancelDomiciliationRequest(@PathVariable String id) throws ExceptionMetier {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        domiciliationService.cancelDomiciliationRequest(id);
        return ResponseEntity.ok().body("{\"message\": \"Domiciliation request has been canceled successfully\"}");
    }

    @GetMapping("/all-client-domiciliation-request")
    public ResponseEntity<List<DomiciliationRequestDTO>> findAllDomiciliationRequestsByClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(domiciliationService.findAllDomiciliationRequestByClient());
    }

    @PostMapping("/domiciliations/domiciliation-request/pp")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPP(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            , @RequestPart("cin") MultipartFile cin
            , @RequestPart("denomination")MultipartFile denomination) throws IOException, ExceptionMetier {
        return ResponseEntity.ok(domiciliationService.sendDomiciliationRequestPP(domiciliationPostRequest,cin,denomination));
    }

    @PostMapping("/domiciliations/domiciliation-request/pm/in-process")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPMInProcess(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            , @RequestPart("cin") MultipartFile cin
            , @RequestPart("denomination")MultipartFile denomination
            , @RequestPart("extractRNE")MultipartFile extractRNE) throws IOException, ExceptionMetier {
        return ResponseEntity.ok(domiciliationService.sendDomiciliationRequestPMInProcess(domiciliationPostRequest,cin,denomination,extractRNE));
    }

    @PostMapping("/domiciliations/domiciliation-request/pm/transfer")
    public ResponseEntity<DomiciliationRequestDTO> sendDomiciliationRequestPMTransfer(@RequestPart("domiciliation") @Valid DomiciliationPostRequest domiciliationPostRequest
            ,@RequestPart("cin") MultipartFile cin
            ,@RequestPart("denomination")MultipartFile denomination
            ,@RequestPart("extractRNE")MultipartFile extractRNE
            ,@RequestPart("pvChangeAddress")MultipartFile pvChangeAddress
            ,@RequestPart("oldBusinessLicence")MultipartFile oldBusinessLicence
            ,@RequestPart("oldExistenceDeclaration")MultipartFile oldExistenceDeclaration) throws IOException, ExceptionMetier {
        return ResponseEntity.ok(domiciliationService.sendDomiciliationRequestPMTransfert(domiciliationPostRequest,cin,denomination,extractRNE,pvChangeAddress,oldBusinessLicence,oldExistenceDeclaration));
    }

    @GetMapping("/domiciliation-requests/{id}")
    public ResponseEntity<DomiciliationRequestDTO> findDomiciliationRequestById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.ok().body(domiciliationService.getDomiciliationRequestById(id));
    }

    @PostMapping("/domiciliation-requests/response-client/accept/{id}")
    public ResponseEntity<String> acceptContractTerms(@PathVariable String id) throws ExceptionMetier {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        String message = contratService.acceptContractTermsClient(id);
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");
    }

    @PostMapping("/domiciliation-requests/response-client/reject/{id}")
    public ResponseEntity<String> protestContractTerms(@PathVariable String id, @RequestBody @Valid ClientResponse clientResponse) throws ExceptionMetier {
        if (!controle.domiciliationAMoi(id)) {
            throw new AccesRefuseException();
        }
        String message = contratService.protestContractTermsClient(id,clientResponse);
        return ResponseEntity.ok().body("{\"message\":\"" + message + "\"}");
    }

    @GetMapping("/deadlines")
    public ResponseEntity<List<DeadlineDTO>> findAllDeadlinesByClient() throws ExceptionMetier {
        return ResponseEntity.ok().body(deadlineService.getDeadlinesOfClientAuthenticated());
    }

    @GetMapping("/packs/{id}")
    public ResponseEntity<PackDTO> findPackById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(packService.getPackById(id));
    }

    @GetMapping("/packs")
    public ResponseEntity<List<PackDTO>> findAllPacks() {
        return ResponseEntity.status(HttpStatus.OK).body(packService.getAllPacks());
    }
}
