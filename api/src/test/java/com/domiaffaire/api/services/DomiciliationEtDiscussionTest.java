package com.domiaffaire.api.services;

import com.domiaffaire.api.dto.ChatDTO;
import com.domiaffaire.api.dto.DomiciliationPostRequest;
import com.domiaffaire.api.entities.Chat;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.File;
import com.domiaffaire.api.entities.Pack;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.CompanyStatus;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.LegalForm;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.exceptions.DomiciliationRequestNotFoundException;
import com.domiaffaire.api.exceptions.UserNotFoundException;
import com.domiaffaire.api.mappers.DomiciliationMapper;
import com.domiaffaire.api.mappers.Mapper;
import com.domiaffaire.api.repositories.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Demandes de domiciliation, réponse de l'administration, discussions et utilisateur connecté. */
@ExtendWith(MockitoExtension.class)
class DomiciliationEtDiscussionTest {

    @Mock
    DomiciliationRequestRepository domiciliationRequestRepository;
    @Mock
    FileRepository fileRepository;
    @Mock
    PackRepository packRepository;
    @Mock
    ResponseDomiAdminRepository responseDomiAdminRepository;
    @Mock
    ChatRepository chatRepository;
    @Mock
    MessageRepository messageRepository;
    @Mock
    UserRepository userRepository;
    @Mock
    UtilisateurConnecte utilisateurConnecte;
    @Mock
    DomiciliationMapper domiciliationMapper;
    @Mock
    Mapper mapper;
    @InjectMocks
    DomiciliationService domiciliationService;
    @InjectMocks
    ReponseAdminService reponseAdminService;
    @InjectMocks
    ChatService chatService;

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private static MockMultipartFile fichier(String nom) {
        return new MockMultipartFile(nom, nom + ".pdf", "application/pdf", new byte[]{1, 2, 3});
    }

    private DomiciliationPostRequest demande(String paiement) {
        DomiciliationPostRequest request = new DomiciliationPostRequest();
        request.setCin("01234567");
        request.setDenomination("Société Test");
        request.setPack("p1");
        request.setPaymentMode(paiement);
        request.setCompanyStatus("In Process");
        return request;
    }

    private DomiciliationRequest enregistree() {
        ArgumentCaptor<DomiciliationRequest> demande = ArgumentCaptor.forClass(DomiciliationRequest.class);
        verify(domiciliationRequestRepository).save(demande.capture());
        return demande.getValue();
    }

    private void preparerEnvoi() throws Exception {
        when(utilisateurConnecte.get()).thenReturn(new User());
        when(packRepository.findById("p1")).thenReturn(Optional.of(new Pack()));
        when(fileRepository.save(any(File.class))).thenAnswer(appel -> appel.getArgument(0));
    }

    @Test
    void demandeDUnePersonnePhysique() throws Exception {
        preparerEnvoi();

        domiciliationService.sendDomiciliationRequestPP(demande("Semester"), fichier("cin"), fichier("denomination"));

        DomiciliationRequest d = enregistree();
        assertEquals(LegalForm.NATURAL_PERSON, d.getLegalForm());
        assertEquals(CompanyStatus.IN_PROCESS, d.getCompanyStatus());
        assertEquals(PaymentMode.SEMESTER, d.getPaymentMode());
        assertEquals(6, d.getDomiciliationDocumentsSize());
    }

    @Test
    void demandeDUneSocieteEnTransfert() throws Exception {
        preparerEnvoi();
        DomiciliationPostRequest request = demande("Annually");
        request.setOldLegalForm("Corporation");

        domiciliationService.sendDomiciliationRequestPMTransfert(request, fichier("cin"), fichier("denomination"),
                fichier("rne"), fichier("pv"), fichier("patente"), fichier("declaration"));

        verify(fileRepository, times(6)).save(any(File.class));
        DomiciliationRequest d = enregistree();
        assertEquals(CompanyStatus.TRANSFER, d.getCompanyStatus());
        assertEquals(LegalForm.CORPORATION, d.getOldLegalForm());
        assertEquals(18, d.getDomiciliationDocumentsSize());
    }

    @Test
    void modeDePaiementInconnu() {
        assertNull(DomiciliationService.modeDePaiement("Mensuel"));
        assertEquals(PaymentMode.QUARTER, DomiciliationService.modeDePaiement("Quarter"));
    }

    @Test
    void tranchesDeCapital() {
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setShareCapital(80000.0);
        assertEquals("50K-100K", domiciliationService.getCapitalRange(demande));
        demande.setShareCapital(250000.0);
        assertEquals(">200K", domiciliationService.getCapitalRange(demande));
    }

    @Test
    void listeDesDemandesRemetLesNotificationsAZero() throws Exception {
        User client = new User();
        client.setDomiciliationNotificationCount(4);
        when(utilisateurConnecte.get()).thenReturn(client);
        when(domiciliationRequestRepository.findAllByClientAndDeadlineIsNullOrderByCreatedAtDesc(client)).thenReturn(List.of());

        domiciliationService.findAllDomiciliationRequestByClient();

        assertEquals(0, client.getDomiciliationNotificationCount());
        verify(utilisateurConnecte).enregistrer(client);
    }

    @Test
    void nouveauContratRemplaceLAncien() throws Exception {
        File ancien = new File();
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setContract(ancien);
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(demande));
        when(fileRepository.save(any(File.class))).thenAnswer(appel -> appel.getArgument(0));

        reponseAdminService.addContractFileToDomiciliation("d1", fichier("contrat"));

        verify(fileRepository).delete(ancien);
        assertNotSame(ancien, demande.getContract());
        assertEquals(3, demande.getDomiciliationDocumentsSize());
    }

    @Test
    void refusDeLAdministrationNotifieLeClient() throws Exception {
        User client = new User();
        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setClient(client);
        when(domiciliationRequestRepository.findById("d1")).thenReturn(Optional.of(demande));

        reponseAdminService.rejectDomiciliationRequestAdmin("d1");

        assertEquals(DomiciliationRequestStatus.REJECTED, demande.getStatus());
        assertEquals(1, client.getDomiciliationNotificationCount());
    }

    @Test
    void demandeInconnue() {
        when(domiciliationRequestRepository.findById("d0")).thenReturn(Optional.empty());

        assertThrows(DomiciliationRequestNotFoundException.class, () -> reponseAdminService.addPatenteFileToDomiciliation("d0", fichier("p")));
        assertThrows(DomiciliationRequestNotFoundException.class, () -> domiciliationService.cancelDomiciliationRequest("d0"));
    }

    @Test
    void discussionExistanteReutilisee() throws Exception {
        User client = new User();
        client.setId("cli");
        User comptable = new User();
        comptable.setId("cpt");
        Chat chat = new Chat();
        chat.setClient(client);
        chat.setAccountant(comptable);
        ChatDTO dto = new ChatDTO();
        when(chatRepository.findAll()).thenReturn(List.of(chat));
        when(mapper.fromChatToChatDTO(chat)).thenReturn(dto);

        assertSame(dto, chatService.trouverOuCreer("cli", "cpt"));
        verify(chatRepository, never()).save(any());
    }

    @Test
    void nouvelleDiscussionSiAucune() throws Exception {
        User client = new User();
        when(chatRepository.findAll()).thenReturn(List.of());
        when(userRepository.findById("cli")).thenReturn(Optional.of(client));
        when(utilisateurConnecte.get()).thenReturn(new User());

        chatService.trouverOuCreer("cli", "cpt");

        ArgumentCaptor<Chat> chat = ArgumentCaptor.forClass(Chat.class);
        verify(chatRepository).save(chat.capture());
        assertSame(client, chat.getValue().getClient());
    }

    @Test
    void utilisateurConnecteRetrouveParSonEmail() throws Exception {
        User user = new User();
        UtilisateurConnecte connecte = new UtilisateurConnecte(userRepository);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("a@test.tn", null));
        when(userRepository.findFirstByEmail("a@test.tn")).thenReturn(Optional.of(user));

        assertSame(user, connecte.get());
    }

    @Test
    void utilisateurConnecteInconnu() {
        UtilisateurConnecte connecte = new UtilisateurConnecte(userRepository);
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("x@test.tn", null));
        when(userRepository.findFirstByEmail("x@test.tn")).thenReturn(Optional.empty());

        assertThrows(UserNotFoundException.class, connecte::get);
    }
}
