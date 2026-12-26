package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.CompteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Administration : comptes des clients, des comptables et de l'administrateur. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminController {
    private final CompteService compteService;

    @PutMapping(value = "/update-profile/{id}", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<UserDTO> updateUser(@RequestPart("image") MultipartFile file,
                                        @RequestPart("updateRequest") @Valid UpdateAdminProfileRequest updateAdminProfileRequest,
                                        @PathVariable String id) throws IOException {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compteService.mettreAJourAdmin(updateAdminProfileRequest, file, id));
    }

    @PutMapping("/clients/archive/{id}")
    public ResponseEntity<String> archiveUser(@PathVariable String id) throws ExceptionMetier {
        compteService.archiveProfile(id);
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"User archived successfully\"}");
    }

    @PutMapping("/clients/unarchive/{id}")
    public ResponseEntity<String> unarchiveUser(@PathVariable String id) throws ExceptionMetier {
        compteService.unarchiveProfile(id);
        return ResponseEntity.status(HttpStatus.CREATED).body("{\"message\":\"User unarchived successfully\"}");
    }

    @GetMapping("/{email}")
    public ResponseEntity<User> findClientByEmail(@PathVariable String email) throws ExceptionMetier {
        User admin = compteService.findUserByEmail(email);
        return ResponseEntity.ok(admin);
    }

    @GetMapping("/clients")
    public ResponseEntity<List<ClientDTO>> findAllClients() throws ExceptionMetier {
        List<ClientDTO> users = compteService.findAllClients();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/clients/archived")
    public ResponseEntity<List<ClientDTO>> findAllClientsArchived() throws ExceptionMetier {
        List<ClientDTO> users = compteService.findAllClientsArchived();
        return ResponseEntity.ok(users);
    }

    @GetMapping("/accountants")
    public ResponseEntity<List<AccountantDTO>> findAllComptables() throws ExceptionMetier {
        return ResponseEntity.ok(compteService.findAllAccountants());
    }

    @DeleteMapping("/delete/{email}")
    public ResponseEntity<String> deleteUser(@PathVariable String email) throws ExceptionMetier {
        compteService.deleteAccount(email);
        return ResponseEntity.ok().body("{\"message\": \"User has been deleted successfully\"}");
    }
}
