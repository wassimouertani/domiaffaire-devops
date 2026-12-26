package com.domiaffaire.api.services;

import com.domiaffaire.api.entities.Deadline;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.DeadlineRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de DeadlineServiceImpl (point chaud de l'Analyze : échéancier lancé chaque seconde, H9).
 * Les dépôts sont simulés : on teste la règle de calcul des échéances, pas MongoDB.
 */
@ExtendWith(MockitoExtension.class)
class DeadlineServiceImplTest {

    @Mock
    DeadlineRepository deadlineRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    DomiciliationRequestRepository domiciliationRequestRepository;
    @Mock
    Mapper mapper;
    @InjectMocks
    DeadlineServiceImpl service;

    private static DomiciliationRequest demande(PaymentMode mode, LocalDateTime debut, LocalDateTime limite) {
        Deadline deadline = new Deadline();
        deadline.setDateBeginig(debut);
        deadline.setLimitedDate(limite);
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setPaymentMode(mode);
        demande.setDeadline(deadline);
        return demande;
    }

    @ParameterizedTest(name = "paiement {0} en retard : échéance repoussée de {1} mois")
    @CsvSource({"QUARTER, 3", "SEMESTER, 6", "ANNUALLY, 12"})
    void echeanceDepasseeRepousseeSelonLeModeDePaiement(PaymentMode mode, int mois) {
        LocalDateTime debut = LocalDateTime.now().minusMonths(4);
        LocalDateTime limite = LocalDateTime.now().minusDays(1);
        DomiciliationRequest demande = demande(mode, debut, limite);
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));

        service.checkDeadlines();

        assertEquals(debut.plusMonths(mois), demande.getDeadline().getDateBeginig());
        assertEquals(limite.plusMonths(mois), demande.getDeadline().getLimitedDate());
        assertEquals(1, demande.getDeadline().getCounterOfNotPaidPeriods());
        verify(deadlineRepository).save(demande.getDeadline());
    }

    @Test
    void rappelCinqJoursAvantSansToucherAuxDates() {
        LocalDateTime debut = LocalDateTime.now().minusMonths(2);
        LocalDateTime limite = LocalDateTime.now().plusDays(3);
        DomiciliationRequest demande = demande(PaymentMode.QUARTER, debut, limite);
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));

        service.checkDeadlines();

        assertEquals(limite, demande.getDeadline().getLimitedDate());
        assertEquals(0, demande.getDeadline().getCounterOfNotPaidPeriods());
        verify(domiciliationRequestRepository).save(demande);
        verify(deadlineRepository, never()).save(demande.getDeadline());
    }

    @Test
    void echeanceLointaineSansAction() {
        DomiciliationRequest demande = demande(PaymentMode.QUARTER, LocalDateTime.now(), LocalDateTime.now().plusMonths(2));
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));

        service.checkDeadlines();

        verify(domiciliationRequestRepository, never()).save(demande);
        verify(deadlineRepository, never()).save(demande.getDeadline());
    }

    @Test
    void demandeDejaNotifieeLaisseeTelleQuelle() {
        LocalDateTime limite = LocalDateTime.now().minusDays(1);
        DomiciliationRequest demande = demande(PaymentMode.QUARTER, LocalDateTime.now().minusMonths(4), limite);
        demande.setEmailSent(true);
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));

        service.checkDeadlines();

        assertEquals(limite, demande.getDeadline().getLimitedDate());
        assertEquals(0, demande.getDeadline().getCounterOfNotPaidPeriods());
        verify(domiciliationRequestRepository, never()).save(demande);
        verify(deadlineRepository, never()).save(demande.getDeadline());
    }

    // Action 23 : le découpage de checkDeadlines garde l'ordre des enregistrements de v0 et la valeur
    // de emailSent au moment de chaque enregistrement (true pour le rappel, false après l'échéance dépassée).
    @Test
    void echeanceDepasseeMemeOrdreEtMemeEtatQuEnV0() {
        DomiciliationRequest demande = demande(PaymentMode.QUARTER, LocalDateTime.now().minusMonths(4),
                LocalDateTime.now().minusDays(1));
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));
        List<Boolean> etatsEnregistres = new ArrayList<>();
        when(domiciliationRequestRepository.save(demande)).thenAnswer(appel -> {
            etatsEnregistres.add(demande.isEmailSent());
            return demande;
        });

        service.checkDeadlines();

        verify(domiciliationRequestRepository, times(2)).save(demande);
        verify(deadlineRepository, times(1)).save(demande.getDeadline());
        InOrder ordre = inOrder(domiciliationRequestRepository, deadlineRepository);
        ordre.verify(domiciliationRequestRepository).save(demande);
        ordre.verify(deadlineRepository).save(demande.getDeadline());
        ordre.verify(domiciliationRequestRepository).save(demande);
        ordre.verifyNoMoreInteractions();
        assertEquals(List.of(true, false), etatsEnregistres);
        assertFalse(demande.isEmailSent());
    }

    @Test
    void echeanceDepasseeSansModeDePaiementDatesInchangees() {
        LocalDateTime debut = LocalDateTime.now().minusMonths(4);
        LocalDateTime limite = LocalDateTime.now().minusDays(1);
        DomiciliationRequest demande = demande(null, debut, limite);
        when(domiciliationRequestRepository.findAllByDeadlineNotNull()).thenReturn(List.of(demande));

        service.checkDeadlines();

        assertEquals(debut, demande.getDeadline().getDateBeginig());
        assertEquals(limite, demande.getDeadline().getLimitedDate());
        assertEquals(1, demande.getDeadline().getCounterOfNotPaidPeriods());
        verify(deadlineRepository).save(demande.getDeadline());
    }

    @ParameterizedTest(name = "échéance dans {0} jours : tranche « {1} »")
    @CsvSource({"3, 7 jours", "10, 15 jours", "20, 30 jours", "60, >30 jours"})
    void trancheDeDelai(int jours, String tranche) {
        Deadline deadline = new Deadline();
        deadline.setLimitedDate(LocalDateTime.now().plusDays(jours).plusHours(1));

        assertEquals(tranche, service.getDelayRange(deadline));
    }

    @Test
    void echeancesDUnClientInconnu() {
        when(userRepository.findById("inconnu")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, () -> service.getDeadlinesOfClientById("inconnu"));
    }
}
