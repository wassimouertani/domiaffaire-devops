package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.FileDTO;
import com.domiaffaire.api.dto.RenameFileRequest;
import com.domiaffaire.api.entities.File;
import com.domiaffaire.api.exceptions.FileNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.FileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/** Documents de création d'entreprise publiés par l'administration. */
@Service
@RequiredArgsConstructor
public class DocumentService {
    private static final String FILE_NOT_FOUND = "File not found";
    private static final String UPLOADED = "File uploaded successfully : ";

    private final FileRepository fileRepository;
    private final Mapper mapper;

    private File trouver(String id) throws FileNotFoundException {
        return fileRepository.findById(id).orElseThrow(() -> new FileNotFoundException(FILE_NOT_FOUND));
    }

    public void deleteFile(String id) throws FileNotFoundException {
        fileRepository.delete(trouver(id));
    }

    public FileDTO getFileById(String id) throws FileNotFoundException {
        return mapper.fromFileToFileDTO(trouver(id));
    }

    public List<FileDTO> findAllFiles() {
        return fileRepository.findAll().stream().map(mapper::fromFileToFileDTO).toList();
    }

    public List<FileDTO> findAllFilesCompanyCreation() {
        return fileRepository.findAllByCompanyCreationIsTrue().stream().map(mapper::fromFileToFileDTO).toList();
    }

    public String uploadFile(MultipartFile file) throws IOException {
        fileRepository.save(Fichiers.depuis(file));
        return UPLOADED + file.getOriginalFilename();
    }

    public String uploadFileCompanyCreation(MultipartFile file) throws IOException {
        File document = Fichiers.depuis(file);
        document.setCompanyCreation(true);
        fileRepository.save(document);
        return UPLOADED + file.getOriginalFilename();
    }

    /** Renomme le fichier en gardant l'extension de son type réel. */
    public FileDTO renameFile(RenameFileRequest renameFileRequest, String id) throws FileNotFoundException {
        File savedFile = trouver(id);
        String extension = savedFile.getType().substring(savedFile.getType().lastIndexOf("/") + 1);
        String newName = renameFileRequest.getName();
        if (newName.contains(".")) {
            String providedExtension = newName.substring(newName.lastIndexOf(".") + 1);
            if (!providedExtension.equalsIgnoreCase(extension)) {
                newName = newName.substring(0, newName.lastIndexOf(".")) + "." + extension;
            }
        } else {
            newName += "." + extension;
        }
        savedFile.setName(newName);
        fileRepository.save(savedFile);
        return mapper.fromFileToFileDTO(savedFile);
    }

    public FileDTO updateFile(MultipartFile file, String id) throws FileNotFoundException, IOException {
        File savedFile = trouver(id);
        savedFile.setFileData(file.getBytes());
        savedFile.setName(file.getOriginalFilename());
        savedFile.setType(file.getContentType());
        fileRepository.save(savedFile);
        return mapper.fromFileToFileDTO(savedFile);
    }
}
