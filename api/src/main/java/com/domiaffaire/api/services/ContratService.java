package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ClientResponse;
import com.domiaffaire.api.dto.UpdateNetPayableRequest;
import com.domiaffaire.api.entities.Deadline;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.Pack;
import com.domiaffaire.api.entities.ResponseClient;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.DomiciliationRequestNotFoundException;
import com.domiaffaire.api.repositories.DeadlineRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.PackRepository;
import com.domiaffaire.api.repositories.ResponseClientRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Réponse du client au contrat proposé, échéance et net à payer. */
@Service
@RequiredArgsConstructor
public class ContratService {
    private final DomiciliationRequestRepository domiciliationRequestRepository;
    private final ResponseClientRepository responseClientRepository;
    private final DeadlineRepository deadlineRepository;
    private final PackRepository packRepository;
    private final UtilisateurConnecte utilisateurConnecte;

    private DomiciliationRequest trouver(String id) throws DomiciliationRequestNotFoundException {
        return domiciliationRequestRepository.findById(id)
                .orElseThrow(() -> new DomiciliationRequestNotFoundException(DomiciliationService.NOT_FOUND));
    }

    /** Nombre de mois payés d'avance selon le mode de paiement (0 si non renseigné). */
    static int moisDePaiement(PaymentMode mode) {
        if (mode == null) {
            return 0;
        }
        return switch (mode) {
            case QUARTER -> 3;
            case SEMESTER -> 6;
            case ANNUALLY -> 12;
        };
    }

    /** L'administrateur qui a répondu reçoit une notification de plus. */
    private void notifierAdmin(DomiciliationRequest demande) {
        User admin = demande.getResponseDomiAdmin().getResponsedBy();
        admin.setDomiciliationNotificationCount(admin.getDomiciliationNotificationCount() + 1);
        utilisateurConnecte.enregistrer(admin);
    }

    private void enregistrerReponse(DomiciliationRequest demande, com.domiaffaire.api.enums.ClientResponse choix,
                                    String objection) {
        ResponseClient reponse = new ResponseClient();
        reponse.setResponse(choix);
        if (objection != null) {
            reponse.setObjectionArgument(objection);
        }
        responseClientRepository.save(reponse);
        demande.setClientConfirmation(reponse);
    }

    /** Le client accepte : il rejoint le pack et sa première échéance est créée. */
    public String acceptContractTermsClient(String id) throws DomiciliationRequestNotFoundException {
        DomiciliationRequest demande = trouver(id);
        enregistrerReponse(demande, com.domiaffaire.api.enums.ClientResponse.ACCEPTED, null);
        Deadline echeance = new Deadline();
        int mois = moisDePaiement(demande.getPaymentMode());
        if (mois > 0) {
            echeance.setLimitedDate(echeance.getDateBeginig().plusMonths(mois));
        }
        Pack pack = demande.getPack();
        pack.getUsers().add(demande.getClient());
        pack.setUserCount(pack.getUsers().size());
        packRepository.save(pack);
        notifierAdmin(demande);
        echeance.setPackPrice(pack.getPrice());
        echeance.setNetPayable(calculateNetPayable(pack.getPrice(), mois, 1));
        echeance.setCounterOfNotPaidPeriods(0);
        deadlineRepository.save(echeance);
        demande.setDeadline(echeance);
        User client = demande.getClient();
        demande.setDocumentCode(client.getFirstName() + "_" + client.getLastName() + "_" + LocalDateTime.now());
        domiciliationRequestRepository.save(demande);
        return "You have accepted the terms of the contract.";
    }

    /** Le client conteste : au-delà de 2 contestations, la demande est refusée. */
    public String protestContractTermsClient(String id, ClientResponse clientResponse) throws DomiciliationRequestNotFoundException {
        DomiciliationRequest demande = trouver(id);
        if (demande.getProtestCount() >= 2) {
            demande.setStatus(DomiciliationRequestStatus.REJECTED);
            demande.calculateDocumentsSize();
            domiciliationRequestRepository.save(demande);
            return "saye maadch njmou ne9blou hata protest sakarna";
        }
        enregistrerReponse(demande, com.domiaffaire.api.enums.ClientResponse.REJECTED, clientResponse.getObjectionArgument());
        notifierAdmin(demande);
        demande.setProtestCount(demande.getProtestCount() + 1);
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
        return "Your response is sent to the administration successfully";
    }

    /** Net à payer : prix x mois, + TVA 19 %, - retenue à la source 10 %, + timbre, arrondi à 3 décimales. */
    public BigDecimal calculateNetPayable(float pack, int paymentMode, int timbre) {
        BigDecimal totalHTVA = BigDecimal.valueOf(pack).multiply(BigDecimal.valueOf(paymentMode));
        BigDecimal totalTTC = totalHTVA.add(totalHTVA.multiply(BigDecimal.valueOf(0.19)));
        BigDecimal retenue = totalTTC.multiply(BigDecimal.valueOf(0.1));
        return totalTTC.subtract(retenue).add(BigDecimal.valueOf(timbre)).setScale(3, RoundingMode.HALF_UP);
    }

    public String updateNetPayable(String id, UpdateNetPayableRequest request) throws DomiciliationRequestNotFoundException {
        DomiciliationRequest demande = trouver(id);
        Deadline echeance = demande.getDeadline();
        if (echeance == null) {
            throw new DomiciliationRequestNotFoundException("This domiciliation have no deadline");
        }
        echeance.setPackPrice(request.getPrice());
        echeance.setNetPayable(calculateNetPayable(request.getPrice(), moisDePaiement(demande.getPaymentMode()), 1));
        deadlineRepository.save(echeance);
        demande.calculateDocumentsSize();
        domiciliationRequestRepository.save(demande);
        return "Price updated successfully";
    }
}
