package com.domiaffaire.api.integration;

import com.domiaffaire.api.dto.ChatMessage;
import com.domiaffaire.api.dto.DeadlineFilterRequest;
import com.domiaffaire.api.dto.DomiciliationPostRequest;
import com.domiaffaire.api.dto.FileDTO;
import com.domiaffaire.api.dto.PackRequest;
import com.domiaffaire.api.dto.RecommendationRequest;
import com.domiaffaire.api.dto.RenameFileRequest;
import com.domiaffaire.api.dto.RoomRequest;
import com.domiaffaire.api.dto.SignupRequest;
import com.domiaffaire.api.dto.Slot;
import com.domiaffaire.api.dto.UpdateProfileRequest;
import com.domiaffaire.api.entities.Reservation;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.LegalForm;
import com.domiaffaire.api.enums.ReservationStatus;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.FileNotFoundException;
import com.domiaffaire.api.exceptions.RoomNotFoundException;
import com.domiaffaire.api.exceptions.WrongCodeAccountantException;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.ReservationRepository;
import com.domiaffaire.api.repositories.UserRepository;
import com.domiaffaire.api.services.AuthServiceImpl;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.ChatService;
import com.domiaffaire.api.services.CompteService;
import com.domiaffaire.api.services.ContratService;
import com.domiaffaire.api.services.DocumentService;
import com.domiaffaire.api.services.DomiciliationService;
import com.domiaffaire.api.services.PackService;
import com.domiaffaire.api.services.ReponseAdminService;
import com.domiaffaire.api.services.ReservationServiceImpl;
import com.domiaffaire.api.services.SalleService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test d'intégration 3 : parcours d'administration (personnes morales, listes de l'admin, chat, fichiers,
 * salles et réservations, inscription), à travers les services et une vraie base MongoDB.
 */
class ParcoursAdministrationIT extends IntegrationSupport {

    @Autowired
    ChatService chatService;
    @Autowired
    CompteService compteService;
    @Autowired
    ContratService contratService;
    @Autowired
    DocumentService documentService;
    @Autowired
    DomiciliationService domiciliationService;
    @Autowired
    PackService packService;
    @Autowired
    ReponseAdminService reponseAdminService;
    @Autowired
    ReservationServiceImpl reservationService;
    @Autowired
    SalleService salleService;
    @Autowired
    DeadlineServiceImpl deadlineService;
    @Autowired
    AuthServiceImpl authService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    DomiciliationRequestRepository domiciliationRepository;
    @Autowired
    ReservationRepository reservationRepository;

    private static MockMultipartFile fichier(String nom) {
        return new MockMultipartFile(nom, nom + ".pdf", "application/pdf", new byte[]{4, 5, 6, 7});
    }

    private User compte(UserRole role) {
        User user = new User();
        user.setEmail(role.name().toLowerCase() + "-" + UUID.randomUUID() + "@test.local");
        user.setFirstName("Prenom");
        user.setLastName("Nom");
        user.setUserRole(role);
        user.setEnabled(true);
        return userRepository.save(user);
    }

    private static void connecter(User user) {
        SecurityContextHolder.getContext()
                .setAuthentication(new TestingAuthenticationToken(user.getEmail(), null, user.getUserRole().name()));
    }

    @AfterEach
    void deconnecter() {
        SecurityContextHolder.clearContext();
    }

    private String pack() {
        PackRequest request = new PackRequest();
        request.setDesignation("Pack societe");
        request.setDescription("Description");
        request.setPrice(120f);
        return packService.addPack(request).getId();
    }

    private DomiciliationPostRequest demandeSociete(String paiement, double capital) {
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin("11223344");
        demande.setDenomination("SARL test");
        demande.setDraftStatus("Statuts");
        demande.setShareCapital(capital);
        demande.setManagement("Gerant");
        demande.setPack(pack());
        demande.setPaymentMode(paiement);
        return demande;
    }

    @Test
    void personnesMoralesEnCreationEtEnTransfertVuesParLAdmin() throws Exception {
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);
        connecter(client);
        String enCreation = domiciliationService.sendDomiciliationRequestPMInProcess(demandeSociete("Annually", 30000),
                fichier("cin"), fichier("denomination"), fichier("rne")).getId();
        DomiciliationPostRequest transfert = demandeSociete("Semester", 150000);
        transfert.setOldLegalForm("Corporation");
        transfert.setOldDraftStatus("Anciens statuts");
        transfert.setOldShareCapital(100000.0);
        transfert.setOldManagement("Ancien gerant");
        String enTransfert = domiciliationService.sendDomiciliationRequestPMTransfert(transfert, fichier("cin"), fichier("denomination"),
                fichier("rne"), fichier("pv"), fichier("patente"), fichier("declaration")).getId();
        assertEquals(LegalForm.CORPORATION, domiciliationRepository.findById(enTransfert).orElseThrow().getOldLegalForm());

        connecter(admin);
        assertTrue(domiciliationService.findAllDomiciliationRequests().size() >= 2);
        assertTrue(domiciliationService.findAllDomiciliationRequestsInProcess().size() >= 2);
        assertEquals("Domiciliation request rejected", reponseAdminService.rejectDomiciliationRequestAdmin(enCreation));
        assertEquals(DomiciliationRequestStatus.REJECTED, domiciliationRepository.findById(enCreation).orElseThrow().getStatus());
        assertFalse(domiciliationService.findAllDomiciliationRequestsRejected().isEmpty());
        reponseAdminService.acceptDomiciliationRequestAdmin(enTransfert, fichier("projet"));
        assertFalse(domiciliationService.findAllDomiciliationRequestsAccepted().isEmpty());
        assertNotNull(domiciliationService.getDomiciliationRequestById(enTransfert));
        assertFalse(domiciliationService.getCapitalSocialDistribution().isEmpty());
        assertNotNull(domiciliationService.findAllDomiciliationDocuments());
    }

    @Test
    void echeancesFiltreesEtReparties() throws Exception {
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);
        connecter(client);
        String id = domiciliationService.sendDomiciliationRequestPMInProcess(demandeSociete("Quarter", 60000),
                fichier("cin"), fichier("denomination"), fichier("rne")).getId();
        connecter(admin);
        reponseAdminService.acceptDomiciliationRequestAdmin(id, fichier("projet"));
        connecter(client);
        contratService.acceptContractTermsClient(id);

        DeadlineFilterRequest filtre = new DeadlineFilterRequest();
        filtre.setDate1(LocalDateTime.now());
        filtre.setDate2(LocalDateTime.now().plusMonths(4));
        assertFalse(deadlineService.getDeadlinesBetweenTwoDates(filtre).isEmpty());
        assertNotNull(deadlineService.getDeadlinesBetweenTwoDatesFixed());
        assertFalse(deadlineService.getDeadlineDistribution().isEmpty());
    }

    @Test
    void chatEntreClientEtComptable() throws Exception {
        User client = compte(UserRole.CLIENT);
        User comptable = compte(UserRole.ACCOUNTANT);
        connecter(comptable);
        String idChat = chatService.createChat(client.getId(), comptable.getId()).getId();

        connecter(client);
        chatService.sendMessage(idChat, new ChatMessage("Bonjour", client));
        assertEquals(1, chatService.getAllMessagesByChat(idChat).size());
        assertNotNull(chatService.getChatById(idChat));
    }

    @Test
    void fichiersEnvoyesRenommesRemplacesSupprimes() throws Exception {
        documentService.uploadFile(fichier("note"));
        documentService.uploadFileCompanyCreation(fichier("statuts"));
        assertFalse(documentService.findAllFilesCompanyCreation().isEmpty());
        List<FileDTO> fichiers = documentService.findAllFiles();
        String id = fichiers.get(fichiers.size() - 1).getId();

        RenameFileRequest nom = new RenameFileRequest();
        nom.setName("renomme.pdf");
        assertEquals("renomme.pdf", documentService.renameFile(nom, id).getName());
        documentService.updateFile(fichier("nouvelle-version"), id);
        assertNotNull(documentService.getFileById(id));
        documentService.deleteFile(id);
        assertThrows(FileNotFoundException.class, () -> documentService.getFileById(id));
    }

    @Test
    void listesDesUtilisateursEtProfils() throws Exception {
        User client = compte(UserRole.CLIENT);
        User comptable = compte(UserRole.ACCOUNTANT);
        User archive = compte(UserRole.CLIENT);
        compteService.archiveProfile(archive.getId());

        assertFalse(compteService.findAllUsers().isEmpty());
        assertTrue(compteService.findAllClients().stream().anyMatch(c -> client.getEmail().equals(c.getEmail())));
        assertFalse(compteService.findAllAccountants().isEmpty());
        assertFalse(compteService.findAllClientsArchived().isEmpty());

        UpdateProfileRequest profil = new UpdateProfileRequest();
        profil.setFirstName("Nouveau");
        profil.setLastName("Nom");
        profil.setPhoneNumber("22333444");
        compteService.updateUser(profil, new byte[]{1}, "CLIENT", client.getId());
        compteService.updateUser(profil, new byte[]{1}, "ACCOUNTANT", comptable.getId());
        assertEquals("Nouveau", userRepository.findById(client.getId()).orElseThrow().getFirstName());
        assertEquals("Nouveau", userRepository.findById(comptable.getId()).orElseThrow().getFirstName());
    }

    @Test
    void sallesEtReservations() throws Exception {
        RoomRequest salle = new RoomRequest();
        salle.setName("Salle A");
        salle.setNbrPlaces(8);
        salle.setEquipments(new ArrayList<>(List.of("Projecteur", "Wifi")));
        String idSalle = salleService.addRoom(salle).getId();
        salle.setNbrPlaces(10);
        assertEquals(10, salleService.updateRoom(idSalle, salle).getNbrPlaces());
        assertFalse(salleService.getAllRooms().isEmpty());

        User client = compte(UserRole.CLIENT);
        connecter(client);
        Slot creneau = new Slot();
        creneau.setDate(LocalDate.now().plusDays(2).toString());
        creneau.setStart_time("09:00");
        creneau.setEnd_time("10:00");
        RecommendationRequest demande = new RecommendationRequest();
        demande.setRoom_id(idSalle);
        demande.setSlots(List.of(creneau, creneau));
        assertEquals("Reservations are saved", reservationService.addReservation(demande));

        List<Reservation> reservations = reservationRepository.findAllByStatusIs(ReservationStatus.IN_PROGRESS).stream()
                .filter(r -> idSalle.equals(r.getRoom().getId())).toList();
        assertEquals(2, reservations.size());
        assertFalse(reservationService.getAllReservations().isEmpty());
        assertEquals("Reservation validated successfully", reservationService.acceptReservation(reservations.get(0).getId()));
        assertEquals("Reservation rejected successfully", reservationService.rejectReservation(reservations.get(1).getId()));
        assertNotNull(reservationService.getReservationById(reservations.get(0).getId()));
        assertFalse(reservationService.getEquipmentDistribution().isEmpty());

        salleService.deleteRoom(idSalle);
        assertThrows(RoomNotFoundException.class, () -> salleService.getRoomById(idSalle));
    }

    @Test
    void inscriptionClientEtComptableSansCodeValide() throws Exception {
        SignupRequest inscription = new SignupRequest();
        inscription.setEmail("inscrit-" + UUID.randomUUID() + "@test.local");
        inscription.setFirstName("Prenom");
        inscription.setLastName("Nom");
        inscription.setPwd("Motdepasse1");
        inscription.setPhoneNumber("21234567");
        inscription.setRole("CLIENT");
        User cree = authService.createUser(inscription, new byte[]{1});
        assertEquals(UserRole.CLIENT, cree.getUserRole());
        assertTrue(authService.hasUserWithEmail(inscription.getEmail()));

        inscription.setEmail("comptable-" + UUID.randomUUID() + "@test.local");
        inscription.setRole("ACCOUNTANT");
        inscription.setCode("code-faux");
        assertThrows(WrongCodeAccountantException.class, () -> authService.createUser(inscription, new byte[]{1}));
        assertFalse(authService.hasUserWithEmail(inscription.getEmail()));
    }
}
