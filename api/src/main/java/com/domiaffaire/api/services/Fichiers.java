package com.domiaffaire.api.services;

import com.domiaffaire.api.entities.File;
import com.domiaffaire.api.exceptions.RequeteInvalideException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Set;

/** Fichiers envoyés : construction d'un File (bloc recopié 17 fois avant) et types acceptés. */
public final class Fichiers {
    private static final Set<String> IMAGES = Set.of("image/jpeg", "image/png", "image/bmp");
    private static final Set<String> DOCUMENTS = Set.of("application/pdf", "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document");

    private Fichiers() {
    }

    public static File depuis(MultipartFile fichier) throws IOException {
        return File.builder()
                .name(fichier.getOriginalFilename())
                .type(fichier.getContentType())
                .fileData(fichier.getBytes())
                .size(fichier.getSize())
                .build();
    }

    /** Refuse (400) un fichier qui n'est pas une image JPEG, PNG ou BMP. */
    public static void exigerImage(MultipartFile fichier) {
        exigerType(fichier, IMAGES, "Error: Only images files are allowed");
    }

    /** Refuse (400) un fichier qui n'est pas un PDF ou un document Word. */
    public static void exigerDocument(MultipartFile fichier) {
        exigerType(fichier, DOCUMENTS, "Error: Only PDF or DOC files are allowed");
    }

    private static void exigerType(MultipartFile fichier, Set<String> types, String message) {
        if (fichier == null || !types.contains(fichier.getContentType())) {
            throw new RequeteInvalideException(message);
        }
    }
}
