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
import com.domiaffaire.api.services.BlogCategorieService;
import com.domiaffaire.api.services.BlogService;
import com.domiaffaire.api.services.BlogUtilisateurService;
import com.domiaffaire.api.services.ChatService;
import com.domiaffaire.api.services.CompteService;
import com.domiaffaire.api.services.ConsultationService;
import com.domiaffaire.api.services.ContratService;
import com.domiaffaire.api.services.DomiciliationService;
import com.domiaffaire.api.services.FaqService;
import com.domiaffaire.api.services.PackService;
import com.domiaffaire.api.services.ReponseAdminService;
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
    BlogCategorieService blogCategorieService;
    @Autowired
    BlogService blogService;
    @Autowired
    BlogUtilisateurService blogUtilisateurService;
    @Autowired
    ChatService chatService;
    @Autowired
    CompteService compteService;
    @Autowired
    ConsultationService consultationService;
    @Autowired
    ContratService contratService;
    @Autowired
    DomiciliationService domiciliationService;
    @Autowired
    FaqService faqService;
    @Autowired
    PackService packService;
    @Autowired
    ReponseAdminService reponseAdminService;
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
        PackDTO pack = packService.addPack(packRequest("Pack test", 100f));
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);

        connecter(client);
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin("12345678");
        demande.setDenomination("Societe test");
        demande.setCompanyStatus("In Process");
        demande.setPack(pack.getId());
        demande.setPaymentMode("Quarter");
        String id = domiciliationService.sendDomiciliationRequestPP(demande, fichier("cin"), fichier("denomination")).getId();
        assertEquals(1, domiciliationService.findAllDomiciliationRequestByClient().size());

        connecter(admin);
        assertEquals("Domiciliation request accepted", reponseAdminService.acceptDomiciliationRequestAdmin(id, fichier("projet")));
        reponseAdminService.addPatenteFileToDomiciliation(id, fichier("patente"));
        reponseAdminService.addContractFileToDomiciliation(id, fichier("contrat"));
        reponseAdminService.addExistenceDeclaration(id, fichier("declaration"));
        assertEquals(DomiciliationRequestStatus.ACCEPTED, domiciliationRepository.findById(id).orElseThrow().getStatus());

        connecter(client);
        contratService.acceptContractTermsClient(id);
        DomiciliationRequest acceptee = domiciliationRepository.findById(id).orElseThrow();
        assertNotNull(acceptee.getDeadline());
        // 100 x 3 mois, TVA 19 %, retenue 10 %, timbre 1
        assertEquals(new BigDecimal("322.300"), acceptee.getDeadline().getNetPayable());
        assertTrue(acceptee.getDomiciliationDocumentsSize() > 0);

        UpdateNetPayableRequest prix = new UpdateNetPayableRequest();
        prix.setPrice(200f);
        contratService.updateNetPayable(id, prix);
        assertEquals(new BigDecimal("643.600"),
                domiciliationRepository.findById(id).orElseThrow().getDeadline().getNetPayable());
        assertEquals(1, deadlineService.getDeadlinesOfClientAuthenticated().size());
        assertEquals(1, deadlineService.getDeadlinesOfClientById(client.getId()).size());
    }

    @Test
    void contestationDuContratPuisRefusAuTroisiemeEssai() throws Exception {
        PackDTO pack = packService.addPack(packRequest("Pack contestation", 80f));
        User client = compte(UserRole.CLIENT);
        User admin = compte(UserRole.ADMIN);
        connecter(client);
        DomiciliationPostRequest demande = new DomiciliationPostRequest();
        demande.setCin("87654321");
        demande.setDenomination("Autre societe");
        demande.setCompanyStatus("Transfer");
        demande.setPack(pack.getId());
        demande.setPaymentMode("Semester");
        String id = domiciliationService.sendDomiciliationRequestPP(demande, fichier("cin"), fichier("denomination")).getId();
        connecter(admin);
        reponseAdminService.acceptDomiciliationRequestAdmin(id, fichier("projet"));

        connecter(client);
        ClientResponse objection = new ClientResponse();
        objection.setObjectionArgument("Prix trop eleve");
        contratService.protestContractTermsClient(id, objection);
        contratService.protestContractTermsClient(id, objection);
        assertEquals(2, domiciliationRepository.findById(id).orElseThrow().getProtestCount());
        contratService.protestContractTermsClient(id, objection);
        assertEquals(DomiciliationRequestStatus.REJECTED, domiciliationRepository.findById(id).orElseThrow().getStatus());

        domiciliationService.cancelDomiciliationRequest(id);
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
        String id = consultationService.addConsultationRequest(demande).getId();
        assertEquals(1, consultationService.findAllConsultationsByClient().size());

        connecter(comptable);
        assertNotNull(consultationService.validateConsultationRequest(id));
        // une deuxième acceptation réutilise le même chat (pas de doublon)
        assertNotNull(consultationService.validateConsultationRequest(id));
        assertEquals(1, chatService.getAllChatsByAuthenticatedUserAccountant().size());
        assertEquals(ConsultationStatus.ACCEPTED, consultationRepository.findById(id).orElseThrow().getStatus());

        consultationService.rejectConsultationRequest(id);
        ConsultationRequest refusee = consultationRepository.findById(id).orElseThrow();
        assertEquals(ConsultationStatus.REJECTED, refusee.getStatus());
        assertFalse(consultationService.findAllConsultationsAcceptedOrRejected().isEmpty());

        connecter(client);
        assertEquals(1, chatService.getAllChatsByAuthenticatedUserClient().size());
        consultationService.cancelConsultationRequest(id);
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
        String idCategorie = blogCategorieService.addBlogCategory(categorie).getId();

        connecter(comptable);
        BlogRequest article = new BlogRequest();
        article.setTitle("Titre");
        article.setContent("Contenu");
        article.setCategory(idCategorie);
        String idBlog = blogService.addBlog(article, fichier("image")).getId();
        assertEquals(1, blogService.getAllBlogsByAuthenticatedAccountant().size());
        assertEquals(1, blogService.getAllBlogsByCategory(idCategorie).size());
        article.setTitle("Titre modifie");
        article.setCategory(null);
        BlogDTO modifie = blogService.updateBlog(article, idBlog, fichier("image2"));
        assertEquals("Titre modifie", modifie.getTitle());

        connecter(client);
        assertEquals(1, blogUtilisateurService.saveBlogForClient(idBlog).size());
        assertThrows(BlogAlreadyExistsException.class, () -> blogUtilisateurService.saveBlogForClient(idBlog));
        assertEquals(1, blogUtilisateurService.getAllSavedBlogsByClient().size());
        blogUtilisateurService.unsaveBlogForClient(idBlog);
        assertTrue(blogUtilisateurService.getAllSavedBlogsByClient().isEmpty());

        connecter(comptable);
        blogUtilisateurService.archiveBlog(idBlog);
        assertEquals(1, blogUtilisateurService.getAllBlogsArchivedByUser().size());
        blogUtilisateurService.desarchiveBlog(idBlog);
        assertTrue(blogUtilisateurService.getAllBlogsArchivedByUser().isEmpty());

        blogCategorieService.deleteBlogCategory(idCategorie);
        blogService.deleteBlog(idBlog);
        assertFalse(blogService.getAllBlogs().stream().anyMatch(b -> idBlog.equals(b.getId())));
    }

    @Test
    void packEtFaqCreesModifiesSupprimes() throws Exception {
        PackDTO pack = packService.addPack(packRequest("Pack CRUD", 50f));
        PackDTO modifie = packService.updatePack(packRequest("Pack CRUD modifie", 60f), pack.getId());
        assertEquals(60f, modifie.getPrice());
        assertTrue(packService.getAllPacks().stream().anyMatch(p -> pack.getId().equals(p.getId())));
        assertFalse(packService.getPackCounts().isEmpty());
        packService.deletePack(pack.getId());
        assertThrows(PackNotFoundException.class, () -> packService.getPackById(pack.getId()));

        FaqRequest faq = new FaqRequest();
        faq.setQuestion("Question ?");
        faq.setAnswer("Reponse");
        String idFaq = faqService.addFaq(faq).getId();
        faq.setAnswer("Nouvelle reponse");
        assertEquals("Nouvelle reponse", faqService.updateFaq(faq, idFaq).getAnswer());
        assertFalse(faqService.getAllFaqs().isEmpty());
        faqService.deleteFaq(idFaq);
        assertThrows(FaqNotFoundException.class, () -> faqService.getFaqById(idFaq));
    }

    @Test
    void profilArchivePuisRestaurePuisSupprime() throws Exception {
        User client = compte(UserRole.CLIENT);
        compteService.archiveProfile(client.getId());
        assertFalse(userRepository.findById(client.getId()).orElseThrow().isNotArchived());
        compteService.unarchiveProfile(client.getId());
        assertTrue(userRepository.findById(client.getId()).orElseThrow().isNotArchived());
        assertNotNull(compteService.findUserByEmail(client.getEmail()));
        compteService.deleteAccount(client.getEmail());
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
