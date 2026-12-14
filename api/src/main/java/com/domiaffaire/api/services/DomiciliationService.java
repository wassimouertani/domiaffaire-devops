package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.CapitalSocialDTO;
import com.domiaffaire.api.dto.DomiciliationPostRequest;
import com.domiaffaire.api.dto.DomiciliationRequestDTO;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.File;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.CompanyStatus;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.LegalForm;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.DomiciliationRequestNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.DomiciliationMapper;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.FileRepository;
import com.domiaffaire.api.repositories.PackRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Demandes de domiciliation : envoi par le client (3 formes juridiques) et consultation des listes. */
@Service
@RequiredArgsConstructor
public class DomiciliationService {
    static final String NOT_FOUND = "Domiciliation request not found";

    private final DomiciliationRequestRepository domiciliationRequestRepository;
    private final FileRepository fileRepository;
    private final PackRepository packRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final DomiciliationMapper mapper;

    private List<DomiciliationRequestDTO> versDto(List<DomiciliationRequest> demandes) {
        return demandes.stream().map(mapper::fromDomiciliationRequestToDomiciliationRequestDTO).toList();
    }

    /** Lister remet à zéro le compteur de notifications de l'utilisateur connecté. */
    private List<DomiciliationRequestDTO> lireEtRemettreAZero(User user, List<DomiciliationRequest> demandes) {
        List<DomiciliationRequestDTO> resultat = versDto(demandes);
        user.setDomiciliationNotificationCount(0);
        utilisateurConnecte.enregistrer(user);
        return resultat;
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationRequestByClient() throws UserNotFoundException {
        User client = utilisateurConnecte.get();
        return lireEtRemettreAZero(client,
                domiciliationRequestRepository.findAllByClientAndDeadlineIsNullOrderByCreatedAtDesc(client));
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationRequests() throws UserNotFoundException {
        User admin = utilisateurConnecte.get();
        return lireEtRemettreAZero(admin, domiciliationRequestRepository.findAll());
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationDocuments() {
        return versDto(domiciliationRequestRepository.findAllByDocumentCodeIsNotNull());
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationRequestsInProcess() {
        return versDto(domiciliationRequestRepository.findAllByStatusIsOrderByCreatedAtDesc(DomiciliationRequestStatus.IN_PROGRESS));
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationRequestsAccepted() {
        return versDto(domiciliationRequestRepository.findAllByStatusIsOrderByCreatedAtDesc(DomiciliationRequestStatus.ACCEPTED));
    }

    public List<DomiciliationRequestDTO> findAllDomiciliationRequestsRejected() {
        return versDto(domiciliationRequestRepository.findAllByStatusIsOrderByCreatedAtDesc(DomiciliationRequestStatus.REJECTED));
    }

    public DomiciliationRequestDTO getDomiciliationRequestById(String id) throws DomiciliationRequestNotFoundException {
        return mapper.fromDomiciliationRequestToDomiciliationRequestDTO(trouver(id));
    }

    public void cancelDomiciliationRequest(String id) throws DomiciliationRequestNotFoundException {
        domiciliationRequestRepository.delete(trouver(id));
    }

    private DomiciliationRequest trouver(String id) throws DomiciliationRequestNotFoundException {
        return domiciliationRequestRepository.findById(id)
                .orElseThrow(() -> new DomiciliationRequestNotFoundException(NOT_FOUND));
    }

    /** Personne physique. */
    public DomiciliationRequestDTO sendDomiciliationRequestPP(DomiciliationPostRequest request, MultipartFile cin,
                                                              MultipartFile denomination) throws UserNotFoundException, IOException {
        DomiciliationRequest demande = nouvelleDemande(request);
        if ("In Process".equals(request.getCompanyStatus())) {
            demande.setCompanyStatus(CompanyStatus.IN_PROCESS);
        } else if ("Transfer".equals(request.getCompanyStatus())) {
            demande.setCompanyStatus(CompanyStatus.TRANSFER);
        }
        demande.setLegalForm(LegalForm.NATURAL_PERSON);
        return enregistrer(demande, request, cin, denomination);
    }

    /** Personne morale en cours de création. */
    public DomiciliationRequestDTO sendDomiciliationRequestPMInProcess(DomiciliationPostRequest request, MultipartFile cin,
                                                                       MultipartFile denomination, MultipartFile extractRNE)
            throws UserNotFoundException, IOException {
        DomiciliationRequest demande = nouvelleSociete(request);
        demande.setCompanyStatus(CompanyStatus.IN_PROCESS);
        demande.setExtractRNE(fileRepository.save(Fichiers.depuis(extractRNE)));
        return enregistrer(demande, request, cin, denomination);
    }

    /** Personne morale en transfert de siège : les documents de l'ancienne adresse sont joints. */
    @SuppressWarnings("java:S107") // un paramètre par document exigé, comme le formulaire du client
    public DomiciliationRequestDTO sendDomiciliationRequestPMTransfert(DomiciliationPostRequest request,
                                                                       MultipartFile cin,
                                                                       MultipartFile denomination,
                                                                       MultipartFile extractRNE,
                                                                       MultipartFile pvChangeAddress,
                                                                       MultipartFile oldBusinessLicence,
                                                                       MultipartFile oldExistenceDeclaration)
            throws UserNotFoundException, IOException {
        DomiciliationRequest demande = nouvelleSociete(request);
        demande.setOldDraftStatus(request.getOldDraftStatus());
        demande.setOldLegalForm("Corporation".equals(request.getOldLegalForm()) ? LegalForm.CORPORATION : LegalForm.NATURAL_PERSON);
        demande.setOldShareCapital(request.getOldShareCapital());
        demande.setOldManagement(request.getOldManagement());
        demande.setCompanyStatus(CompanyStatus.TRANSFER);
        demande.setExtractRNE(fileRepository.save(Fichiers.depuis(extractRNE)));
        demande.setPvChangeAddress(fileRepository.save(Fichiers.depuis(pvChangeAddress)));
        demande.setOldBusinessLicence(fileRepository.save(Fichiers.depuis(oldBusinessLicence)));
        demande.setOldExistenceDeclaration(fileRepository.save(Fichiers.depuis(oldExistenceDeclaration)));
        return enregistrer(demande, request, cin, denomination);
    }

    /** Champs communes à toutes les demandes, envoyées par le client connecté. */
    private DomiciliationRequest nouvelleDemande(DomiciliationPostRequest request) throws UserNotFoundException {
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setCin(request.getCin());
        demande.setDenomination(request.getDenomination());
        demande.setClient(utilisateurConnecte.get());
        return demande;
    }

    private DomiciliationRequest nouvelleSociete(DomiciliationPostRequest request) throws UserNotFoundException {
        DomiciliationRequest demande = nouvelleDemande(request);
        demande.setDraftStatus(request.getDraftStatus());
        demande.setShareCapital(request.getShareCapital());
        demande.setManagement(request.getManagement());
        demande.setLegalForm(LegalForm.CORPORATION);
        return demande;
    }

    /** Joint la CIN et la dénomination, le pack et le mode de paiement, puis enregistre. */
    private DomiciliationRequestDTO enregistrer(DomiciliationRequest demande, DomiciliationPostRequest request,
                                                MultipartFile cin, MultipartFile denomination) throws IOException {
        File savedCin = fileRepository.save(Fichiers.depuis(cin));
        File savedDenomination = fileRepository.save(Fichiers.depuis(denomination));
        demande.setPack(packRepository.findById(request.getPack()).orElseThrow());
        PaymentMode mode = modeDePaiement(request.getPaymentMode());
        if (mode != null) {
            demande.setPaymentMode(mode);
        }
        demande.setCinFile(savedCin);
        demande.setDenominationFile(savedDenomination);
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
        return mapper.fromDomiciliationRequestToDomiciliationRequestDTO(demande);
    }

    static PaymentMode modeDePaiement(String libelle) {
        return switch (libelle) {
            case "Quarter" -> PaymentMode.QUARTER;
            case "Semester" -> PaymentMode.SEMESTER;
            case "Annually" -> PaymentMode.ANNUALLY;
            default -> null;
        };
    }

    public List<CapitalSocialDTO> getCapitalSocialDistribution() {
        Map<String, Long> distribution = domiciliationRequestRepository.findAllByShareCapitalIsNotNull().stream()
                .collect(Collectors.groupingBy(this::getCapitalRange, Collectors.counting()));
        return distribution.entrySet().stream()
                .map(entry -> new CapitalSocialDTO(entry.getKey(), entry.getValue().intValue()))
                .toList();
    }

    public String getCapitalRange(DomiciliationRequest request) {
        double capital = request.getShareCapital();
        if (capital <= 50000) {
            return "0-50K";
        } else if (capital <= 100000) {
            return "50K-100K";
        } else if (capital <= 200000) {
            return "100K-200K";
        }
        return ">200K";
    }
}
