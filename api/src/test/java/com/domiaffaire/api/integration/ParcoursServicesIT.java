package com.domiaffaire.api.integration;

import com.domiaffaire.api.dto.BlogCategoryRequest;
import com.domiaffaire.api.dto.BlogDTO;
import com.domiaffaire.api.dto.BlogRequest;
import com.domiaffaire.api.dto.ClientResponse;
import com.domiaffaire.api.dto.ConsultationPostRequest;
import com.domiaffaire.api.dto.DomiciliationPostRequest;
import com.domiaffaire.api.dto.FaqRequest;
import com.domiaffaire.api.dto.PackDTO;
import com.domiaffaire.api.dto.PackRequest;
import com.domiaffaire.api.dto.UpdateNetPayableRequest;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.entities.ConsultationRequest;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.ConsultationStatus;
import com.domiaffaire.api.enums.DomiciliationRequestStatus;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.exceptions.BlogAlreadyExistsException;
import com.domiaffaire.api.exceptions.FaqNotFoundException;
import com.domiaffaire.api.exceptions.PackNotFoundException;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.UserRepository;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.DomiAffaireServiceImpl;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Test d'intégration 2 : parcours métier de bout en bout à travers les services et une vraie base MongoDB
 * (pas de simulation). Chaque test suit un parcours réel de l'application : domiciliation, consultation, blog, pack, FAQ.
 */
class ParcoursServicesIT extends IntegrationSupport {

    @Autowired
    DomiAffaireServiceImpl service;
    @Autowired
    DeadlineServiceImpl deadlineService;
    @Autowired
    UserRepository userRepository;
    @Autowired
    DomiciliationRequestRepository domiciliationRepository;
    @Autowired
    ConsultationRequestRepository consultationRepository;
    @Autowired
    BlogCategoryRepository categoryRepository;

    private static MockMultipartFile fichier(String nom) {
        return new MockMultipartFile(nom, nom + ".pdf", "application/pdf", new byte[]{1, 2, 3});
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

    @Test
    void domiciliationDeLaDemandeJusquAuContratEtALEcheance() throws Exception {
        PackDTO pack = service.addPack(packRequest("Pack test", 100f));
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);

        connecter(client);
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin("12345678");
        demande.setDenomination("Societe test");
        demande.setCompanyStatus("In Process");
        demande.setPack(pack.getId());
        demande.setPaymentMode("Quarter");
        String id = service.sendDomiciliationRequestPP(demande, fichier("cin"), fichier("denomination")).getId();
        assertEquals(1, service.findAllDomiciliationRequestByClient().size());

        connecter(admin);
        assertEquals("Domiciliation request accepted", service.acceptDomiciliationRequestAdmin(id, fichier("projet")));
        service.addPatenteFileToDomiciliation(id, fichier("patente"));
        service.addContractFileToDomiciliation(id, fichier("contrat"));
        service.addExistenceDeclaration(id, fichier("declaration"));
        assertEquals(DomiciliationRequestStatus.ACCEPTED, domiciliationRepository.findById(id).orElseThrow().getStatus());

        connecter(client);
        service.acceptContractTermsClient(id);
        DomiciliationRequest acceptee = domiciliationRepository.findById(id).orElseThrow();
        assertNotNull(acceptee.getDeadline());
        // 100 x 3 mois, TVA 19 %, retenue 10 %, timbre 1
        assertEquals(new BigDecimal("322.300"), acceptee.getDeadline().getNetPayable());
        assertTrue(acceptee.getDomiciliationDocumentsSize() > 0);

        UpdateNetPayableRequest prix = new UpdateNetPayableRequest();
        prix.setPrice(200f);
        service.updateNetPayable(id, prix);
        assertEquals(new BigDecimal("643.600"),
                domiciliationRepository.findById(id).orElseThrow().getDeadline().getNetPayable());
        assertEquals(1, deadlineService.getDeadlinesOfClientAuthenticated().size());
        assertEquals(1, deadlineService.getDeadlinesOfClientById(client.getId()).size());
    }

    @Test
    void contestationDuContratPuisRefusAuTroisiemeEssai() throws Exception {
        PackDTO pack = service.addPack(packRequest("Pack contestation", 80f));
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);
        connecter(client);
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin("87654321");
        demande.setDenomination("Autre societe");
        demande.setCompanyStatus("Transfer");
        demande.setPack(pack.getId());
        demande.setPaymentMode("Semester");
        String id = service.sendDomiciliationRequestPP(demande, fichier("cin"), fichier("denomination")).getId();
        connecter(admin);
        service.acceptDomiciliationRequestAdmin(id, fichier("projet"));

        connecter(client);
        ClientResponse objection = new ClientResponse();
        objection.setObjectionArgument("Prix trop eleve");
        service.protestContractTermsClient(id, objection);
        service.protestContractTermsClient(id, objection);
        assertEquals(2, domiciliationRepository.findById(id).orElseThrow().getProtestCount());
        service.protestContractTermsClient(id, objection);
        assertEquals(DomiciliationRequestStatus.REJECTED, domiciliationRepository.findById(id).orElseThrow().getStatus());

        service.cancelDomiciliationRequest(id);
        assertFalse(domiciliationRepository.findById(id).isPresent());
    }

    @Test
    void consultationEnvoyeeAccepteeAvecChatPuisRefusee() throws Exception {
        User client = compte(UserRole.CLIENT);
        User comptable = compte(UserRole.ACCOUNTANT);
        connecter(client);
        ConsultationPostRequest demande = new ConsultationPostRequest();
        demande.setSubject("Fiscalite");
        demande.setDetails("Declaration annuelle");
        demande.setBudget(150);
        demande.setProposedDate(LocalDateTime.now().plusDays(3));
        String id = service.addConsultationRequest(demande).getId();
        assertEquals(1, service.findAllConsultationsByClient().size());

        connecter(comptable);
        assertNotNull(service.validateConsultationRequest(id));
        // une deuxième acceptation réutilise le même chat (pas de doublon)
        assertNotNull(service.validateConsultationRequest(id));
        assertEquals(1, service.getAllChatsByAuthenticatedUserAccountant().size());
        assertEquals(ConsultationStatus.ACCEPTED, consultationRepository.findById(id).orElseThrow().getStatus());

        service.rejectConsultationRequest(id);
        ConsultationRequest refusee = consultationRepository.findById(id).orElseThrow();
        assertEquals(ConsultationStatus.REJECTED, refusee.getStatus());
        assertFalse(service.findAllConsultationsAcceptedOrRejected().isEmpty());

        connecter(client);
        assertEquals(1, service.getAllChatsByAuthenticatedUserClient().size());
        service.cancelConsultationRequest(id);
        assertFalse(consultationRepository.findById(id).isPresent());
    }

    @Test
    void blogEcritEnregistreArchivePuisSupprime() throws Exception {
        if (categoryRepository.findByName("Default").isEmpty()) {
            BlogCategory parDefaut = new BlogCategory();
            parDefaut.setName("Default");
            categoryRepository.save(parDefaut);
        }
        User comptable = compte(UserRole.ACCOUNTANT);
        User client = compte(UserRole.CLIENT);
        BlogCategoryRequest categorie = new BlogCategoryRequest();
        categorie.setName("Fiscalite " + UUID.randomUUID());
        String idCategorie = service.addBlogCategory(categorie).getId();

        connecter(comptable);
        BlogRequest article = new BlogRequest();
        article.setTitle("Titre");
        article.setContent("Contenu");
        article.setCategory(idCategorie);
        String idBlog = service.addBlog(article, fichier("image")).getId();
        assertEquals(1, service.getAllBlogsByAuthenticatedAccountant().size());
        assertEquals(1, service.getAllBlogsByCategory(idCategorie).size());
        article.setTitle("Titre modifie");
        article.setCategory(null);
        BlogDTO modifie = service.updateBlog(article, idBlog, fichier("image2"));
        assertEquals("Titre modifie", modifie.getTitle());

        connecter(client);
        assertEquals(1, service.saveBlogForClient(idBlog).size());
        assertThrows(BlogAlreadyExistsException.class, () -> service.saveBlogForClient(idBlog));
        assertEquals(1, service.getAllSavedBlogsByClient().size());
        service.unsaveBlogForClient(idBlog);
        assertTrue(service.getAllSavedBlogsByClient().isEmpty());

        connecter(comptable);
        service.archiveBlog(idBlog);
        assertEquals(1, service.getAllBlogsArchivedByUser().size());
        service.desarchiveBlog(idBlog);
        assertTrue(service.getAllBlogsArchivedByUser().isEmpty());

        service.deleteBlogCategory(idCategorie);
        service.deleteBlog(idBlog);
        assertFalse(service.getAllBlogs().stream().anyMatch(b -> idBlog.equals(b.getId())));
    }

    @Test
    void packEtFaqCreesModifiesSupprimes() throws Exception {
        PackDTO pack = service.addPack(packRequest("Pack CRUD", 50f));
        PackDTO modifie = service.updatePack(packRequest("Pack CRUD modifie", 60f), pack.getId());
        assertEquals(60f, modifie.getPrice());
        assertTrue(service.getAllPacks().stream().anyMatch(p -> pack.getId().equals(p.getId())));
        assertFalse(service.getPackCounts().isEmpty());
        service.deletePack(pack.getId());
        assertThrows(PackNotFoundException.class, () -> service.getPackById(pack.getId()));

        FaqRequest faq = new FaqRequest();
        faq.setQuestion("Question ?");
        faq.setAnswer("Reponse");
        String idFaq = service.addFaq(faq).getId();
        faq.setAnswer("Nouvelle reponse");
        assertEquals("Nouvelle reponse", service.updateFaq(faq, idFaq).getAnswer());
        assertFalse(service.getAllFaqs().isEmpty());
        service.deleteFaq(idFaq);
        assertThrows(FaqNotFoundException.class, () -> service.getFaqById(idFaq));
    }

    @Test
    void profilArchivePuisRestaurePuisSupprime() throws Exception {
        User client = compte(UserRole.CLIENT);
        service.archiveProfile(client.getId());
        assertFalse(userRepository.findById(client.getId()).orElseThrow().isNotArchived());
        service.unarchiveProfile(client.getId());
        assertTrue(userRepository.findById(client.getId()).orElseThrow().isNotArchived());
        assertNotNull(service.findUserByEmail(client.getEmail()));
        service.deleteAccount(client.getEmail());
        assertFalse(userRepository.findById(client.getId()).isPresent());
    }

    private static PackRequest packRequest(String nom, float prix) {
        PackRequest request = new PackRequest();
        request.setDesignation(nom);
        request.setDescription("Description");
        request.setPrice(prix);
        return request;
    }
}
