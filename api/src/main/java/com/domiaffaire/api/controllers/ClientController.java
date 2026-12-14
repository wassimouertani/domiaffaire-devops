package com.domiaffaire.api.controllers;

import com.domiaffaire.api.config.ControleProprietaire;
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

/** Client : son compte. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/clients")
@CrossOrigin(origins = "http://localhost:4200")
public class ClientController {
    private final ControleProprietaire controle;
    private final CompteService compteService;

    @GetMapping("/{email}")
    public ResponseEntity<User> findUserByEmail(@PathVariable String email) throws ExceptionMetier {
        if (!controle.estMonEmail(email)) {
            throw new AccesRefuseException();
        }
        User client = compteService.findUserByEmail(email);
        return ResponseEntity.ok(client);
    }

    @PutMapping(value = "/update-profile/{id}", consumes = {MediaType.MULTIPART_FORM_DATA_VALUE})
    public ResponseEntity<UserDTO> updateUser(@RequestPart("image") MultipartFile file,
                                        @RequestPart("updateRequest") @Valid UpdateProfileRequest updateProfileRequest,
                                        @PathVariable String id) throws IOException {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(compteService.mettreAJourProfil(updateProfileRequest, file, "CLIENT", id));
    }

    @PutMapping("/change-password/{id}")
    public ResponseEntity<String> changePassword(@RequestBody @Valid ChangePasswordRequest changePasswordRequest, @PathVariable String id) throws ExceptionMetier {
        if (!controle.estMonCompte(id)) {
            throw new AccesRefuseException();
        }
        compteService.changePassword(id,changePasswordRequest);
        return  ResponseEntity.ok().body("{\"message\": \"Password has been changed successfully\"}");
    }
}
