package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ClientResponse;
import com.domiaffaire.api.dto.UpdateNetPayableRequest;
import com.domiaffaire.api.entities.Deadline;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.ResponseDomiAdmin;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.DomiciliationRequestNotFoundException;
import com.domiaffaire.api.repositories.DeadlineRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.PackRepository;
import com.domiaffaire.api.repositories.ResponseClientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Contrat : net à payer (tests repris de DomiAffaireServiceImplTest), contestation, changement de prix. */
@ExtendWith(MockitoExtension.class)
class ContratServiceTest {

    @Mock
    DomiciliationRequestRepository domiciliationRequestRepository;
    @Mock
    ResponseClientRepository responseClientRepository;
    @Mock
    DeadlineRepository deadlineRepository;
    @Mock
    PackRepository packRepository;
    @Mock
    UtilisateurConnecte utilisateurConnecte;
    @InjectMocks
    ContratService service;

    @Test
    void netAPayerAvecTvaRetenueALaSourceEtTimbre() {
        // 100 x 3 = 300 HT ; + TVA 19 % = 357 TTC ; - retenue 10 % = 321,3 ; + timbre 1 = 322,300
        assertEquals(new BigDecimal("322.300"), service.calculateNetPayable(100f, 3, 1));
    }

    @Test
    void netAPayerArrondiATroisDecimales() {
        assertEquals(3, service.calculateNetPayable(33.33f, 6, 1).scale());
    }

    @Test
    void moisPayesSelonLeModeDePaiement() {
        assertEquals(3, ContratService.moisDePaiement(PaymentMode.QUARTER));
        assertEquals(6, ContratService.moisDePaiement(PaymentMode.SEMESTER));
        assertEquals(12, ContratService.moisDePaiement(PaymentMode.ANNUALLY));
        assertEquals(0, ContratService.moisDePaiement(null));
    }

    private DomiciliationRequest demandeAvecReponseAdmin() {
        User admin = new User();
        ResponseDomiAdmin reponse = new ResponseDomiAdmin();
        reponse.setResponsedBy(admin);
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setResponseDomiAdmin(reponse);
        return demande;
    }

    @Test
    void contestationNotifieLAdministrateur() throws Exception {
        DomiciliationRequest demande = demandeAvecReponseAdmin();
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(demande));
        ClientResponse objection = new ClientResponse();
        objection.setObjectionArgument("Prix trop élevé");

        assertEquals("Your response is sent to the administration successfully",
                service.protestContractTermsClient("d1", objection));
        assertEquals(1, demande.getProtestCount());
        assertEquals(1, demande.getResponseDomiAdmin().getResponsedBy().getDomiciliationNotificationCount());
        verify(responseClientRepository).save(any());
    }

    @Test
    void troisiemeContestationRefuseLaDemande() throws Exception {
        DomiciliationRequest demande = demandeAvecReponseAdmin();
        demande.setProtestCount(2);
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(demande));

        service.protestContractTermsClient("d1", new ClientResponse());

        assertEquals(DomiciliationRequestStatus.REJECTED, demande.getStatus());
        verifyNoInteractions(responseClientRepository);
    }

    @Test
    void changementDePrixSansEcheance() {
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(new DomiciliationRequest()));

        assertThrows(DomiciliationRequestNotFoundException.class,
                () -> service.updateNetPayable("d1", new UpdateNetPayableRequest()));
    }

    @Test
    void changementDePrixRecalculeLeNetAPayer() throws Exception {
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setPaymentMode(PaymentMode.QUARTER);
        Deadline echeance = new Deadline();
        demande.setDeadline(echeance);
        UpdateNetPayableRequest prix = new UpdateNetPayableRequest();
        prix.setPrice(100f);
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(demande));

        service.updateNetPayable("d1", prix);

        assertEquals(new BigDecimal("322.300"), echeance.getNetPayable());
        verify(deadlineRepository).save(echeance);
    }

    @Test
    void demandeInconnue() {
        when(domiciliationRequestRepository.findById("d0")).thenReturn(Optional.empty());

        assertThrows(DomiciliationRequestNotFoundException.class, () -> service.acceptContractTermsClient("d0"));
    }
}
