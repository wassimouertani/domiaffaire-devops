package com.domiaffaire.api.controllers;

import com.domiaffaire.api.dto.*;
import com.domiaffaire.api.exceptions.*;
import com.domiaffaire.api.services.Fichiers;
import com.domiaffaire.api.services.DocumentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Administration : documents de création d'entreprise. */
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/admin")
public class AdminDocumentController {
    private final DocumentService documentService;

    @PostMapping("/company-creation/documents")
    public ResponseEntity<String> uploadFile(@RequestParam("file") MultipartFile file) throws IOException {
        Fichiers.exigerDocument(file);
        String uploadFile = documentService.uploadFileCompanyCreation(file);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"" + uploadFile + "\"}");
    }

    @PutMapping("/company-creation/documents/rename-file/{id}")
    public ResponseEntity<FileDTO> renameFile(@RequestBody RenameFileRequest renameFileRequest, @PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(documentService.renameFile(renameFileRequest,id));
    }

    @PutMapping("/company-creation/documents/update-file/{id}")
    public ResponseEntity<FileDTO> updateFile(@RequestParam("file") MultipartFile file, @PathVariable String id) throws IOException, ExceptionMetier {
        Fichiers.exigerDocument(file);
        return ResponseEntity.status(HttpStatus.OK).body(documentService.updateFile(file, id));
    }

    @GetMapping("/company-creation/documents")
    public List<FileDTO> findAllFiles(){
        return documentService.findAllFilesCompanyCreation();
    }

    @GetMapping("/company-creation/documents/{id}")
    public ResponseEntity<FileDTO> findFileById(@PathVariable String id) throws ExceptionMetier {
        return ResponseEntity.status(HttpStatus.OK).body(documentService.getFileById(id));
    }

    @DeleteMapping("/company-creation/documents/{id}")
    public ResponseEntity<String> deleteFile(@PathVariable String id) throws ExceptionMetier {
        documentService.deleteFile(id);
        return ResponseEntity.status(HttpStatus.OK).body("{\"message\":\"File deleted successfully\"}");
    }
}
