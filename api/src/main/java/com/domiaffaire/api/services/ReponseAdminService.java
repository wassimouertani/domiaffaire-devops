package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ResponseDomiAdminDTO;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.File;
import com.domiaffaire.api.entities.ResponseDomiAdmin;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.exceptions.DomiciliationRequestNotFoundException;
import com.domiaffaire.api.exceptions.ResponseAdminNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.DomiciliationMapper;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.FileRepository;
import com.domiaffaire.api.repositories.ResponseDomiAdminRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.function.BiConsumer;
import java.util.function.Function;

/** Réponse de l'administration à une demande de domiciliation et documents qu'elle y ajoute. */
@Service
@RequiredArgsConstructor
public class ReponseAdminService {
    private final DomiciliationRequestRepository domiciliationRequestRepository;
    private final FileRepository fileRepository;
    private final ResponseDomiAdminRepository responseDomiAdminRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final DomiciliationMapper mapper;

    private DomiciliationRequest trouver(String id) throws DomiciliationRequestNotFoundException {
        return domiciliationRequestRepository.findById(id)
                .orElseThrow(() -> new DomiciliationRequestNotFoundException(DomiciliationService.NOT_FOUND));
    }

    /** Le client reçoit une notification de plus. */
    private void notifierClient(DomiciliationRequest demande) {
        User client = demande.getClient();
        client.setDomiciliationNotificationCount(client.getDomiciliationNotificationCount() + 1);
        utilisateurConnecte.enregistrer(client);
    }

    public String acceptDomiciliationRequestAdmin(String id, MultipartFile draftContract)
            throws DomiciliationRequestNotFoundException, IOException, UserNotFoundException {
        User admin = utilisateurConnecte.get();
        DomiciliationRequest demande = trouver(id);
        demande.setStatus(DomiciliationRequestStatus.ACCEPTED);
        ResponseDomiAdmin reponse = new ResponseDomiAdmin();
        reponse.setDraftContract(fileRepository.save(Fichiers.depuis(draftContract)));
        reponse.setResponsedBy(admin);
        demande.setResponseDomiAdmin(reponse);
        notifierClient(demande);
        responseDomiAdminRepository.save(reponse);
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
        return "Domiciliation request accepted";
    }

    public String rejectDomiciliationRequestAdmin(String id) throws DomiciliationRequestNotFoundException {
        DomiciliationRequest demande = trouver(id);
        demande.setStatus(DomiciliationRequestStatus.REJECTED);
        notifierClient(demande);
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
        return "Domiciliation request rejected";
    }

    public ResponseDomiAdminDTO getResponseDomiAdminById(String id) throws ResponseAdminNotFoundException {
        ResponseDomiAdmin reponse = responseDomiAdminRepository.findById(id)
                .orElseThrow(() -> new ResponseAdminNotFoundException("Admin response not found"));
        return mapper.fromResponseDomiAdminToResponseDomiAdminDTO(reponse);
    }

    public String addPatenteFileToDomiciliation(String id, MultipartFile businessLicence)
            throws DomiciliationRequestNotFoundException, IOException {
        remplacerDocument(id, businessLicence, DomiciliationRequest::getBusinessLicence, DomiciliationRequest::setBusinessLicence);
        return "Business license added successfully";
    }

    public String addContractFileToDomiciliation(String id, MultipartFile contract)
            throws DomiciliationRequestNotFoundException, IOException {
        remplacerDocument(id, contract, DomiciliationRequest::getContract, DomiciliationRequest::setContract);
        return "Contract added successfully";
    }

    public String addExistenceDeclaration(String id, MultipartFile existenceDeclaration)
            throws DomiciliationRequestNotFoundException, IOException {
        remplacerDocument(id, existenceDeclaration, DomiciliationRequest::getExistenceDeclaration,
                DomiciliationRequest::setExistenceDeclaration);
        return "Existence declaration added successfully";
    }

    /** Remplace un document de la demande : l'ancien fichier est supprimé, le nouveau enregistré. */
    private void remplacerDocument(String id, MultipartFile fichier, Function<DomiciliationRequest, File> lire,
                                   BiConsumer<DomiciliationRequest, File> ecrire)
            throws DomiciliationRequestNotFoundException, IOException {
        DomiciliationRequest demande = trouver(id);
        File ancien = lire.apply(demande);
        if (ancien != null) {
            fileRepository.delete(ancien);
        }
        ecrire.accept(demande, fileRepository.save(Fichiers.depuis(fichier)));
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
    }
}
