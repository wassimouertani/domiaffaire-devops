package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.ConsultationPostRequest;
import com.domiaffaire.api.dto.ConsultationRequestDTO;
import com.domiaffaire.api.entities.ConsultationRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.ConsultationStatus;
import com.domiaffaire.api.exceptions.ConsultationRequestNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/** Demandes de consultation : envoi par le client, réponse du comptable. */
@Service
@RequiredArgsConstructor
public class ConsultationService {
    private static final String NOT_FOUND = "Consultation request not found";

    private final ConsultationRequestRepository consultationRequestRepository;
    private final UtilisateurConnecte utilisateurConnecte;
    private final ChatService chatService;
    private final Mapper mapper;

    private List<ConsultationRequestDTO> versDto(List<ConsultationRequest> demandes) {
        return demandes.stream().map(mapper::fromConsultationRequestToConsultationRequestDTO).toList();
    }

    public List<ConsultationRequestDTO> findAllConsultationsByClient() throws UserNotFoundException {
        return versDto(consultationRequestRepository.findAllBySentByOrderBySentAtDesc(utilisateurConnecte.get()));
    }

    public List<ConsultationRequestDTO> findAllConsultationRequests() {
        return versDto(consultationRequestRepository.findAll());
    }

    public List<ConsultationRequestDTO> findAllConsultationsInProgress() {
        return versDto(consultationRequestRepository.findAllByStatusIsOrderBySentAtDesc(ConsultationStatus.IN_PROGRESS));
    }

    public List<ConsultationRequestDTO> findAllConsultationsAccepted() {
        return versDto(consultationRequestRepository.findAllByStatusIsOrderBySentAtDesc(ConsultationStatus.ACCEPTED));
    }

    public List<ConsultationRequestDTO> findAllConsultationsRejected() {
        return versDto(consultationRequestRepository.findAllByStatusIsOrderBySentAtDesc(ConsultationStatus.REJECTED));
    }

    public List<ConsultationRequestDTO> findAllConsultationsAcceptedOrRejected() {
        return versDto(consultationRequestRepository.findAllByStatusIsOrStatusIsOrderBySentAtDesc(
                ConsultationStatus.ACCEPTED, ConsultationStatus.REJECTED));
    }

    public void cancelConsultationRequest(String id) throws ConsultationRequestNotFoundException {
        ConsultationRequest demande = consultationRequestRepository.findById(id)
                .orElseThrow(() -> new ConsultationRequestNotFoundException(NOT_FOUND));
        consultationRequestRepository.delete(demande);
    }

    /** Le comptable connecté répond à la demande ; renvoie la demande mise à jour et le comptable. */
    private ConsultationRequest repondre(String id, ConsultationStatus statut, User comptable)
            throws ConsultationRequestNotFoundException {
        ConsultationRequest demande = consultationRequestRepository.findById(id)
                .orElseThrow(() -> new ConsultationRequestNotFoundException(NOT_FOUND));
        demande.setSentTo(comptable);
        demande.setFinalConsultationDate(LocalDateTime.now());
        demande.setStatus(statut);
        consultationRequestRepository.save(demande);
        return demande;
    }

    /** Accepte la demande et renvoie la discussion client / comptable (créée si elle n'existe pas). */
    public ChatDTO validateConsultationRequest(String id) throws UserNotFoundException, ConsultationRequestNotFoundException {
        User comptable = utilisateurConnecte.get();
        ConsultationRequest demande = repondre(id, ConsultationStatus.ACCEPTED, comptable);
        return chatService.trouverOuCreer(demande.getSentBy().getId(), comptable.getId());
    }

    public String rejectConsultationRequest(String id) throws UserNotFoundException, ConsultationRequestNotFoundException {
        repondre(id, ConsultationStatus.REJECTED, utilisateurConnecte.get());
        return "Consultation Request Rejected";
    }

    public ConsultationRequestDTO addConsultationRequest(ConsultationPostRequest request) throws UserNotFoundException {
        User client = utilisateurConnecte.get();
        ConsultationRequest demande = new ConsultationRequest();
        demande.setDetails(request.getDetails());
        demande.setBudget(request.getBudget());
        demande.setDraftStatus(request.getDraftStatus());
        demande.setSubject(request.getSubject());
        demande.setSentAt(LocalDateTime.now());
        demande.setProposedDate(request.getProposedDate());
        demande.setSentBy(client);
        consultationRequestRepository.save(demande);
        return mapper.fromConsultationRequestToConsultationRequestDTO(demande);
    }
}
