package com.domiaffaire.api.controllers;

import com.domiaffaire.api.advice.ApplicationExceptionHandler;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.lang.reflect.Constructor;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.withSettings;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

/**
 * Chaque route des contrôleurs (143 routes, même liste qu'en v0) est appelée avec des données valides,
 * les services étant simulés (Mockito). On vérifie qu'elle répond sans erreur serveur (code < 500)
 * et qu'elle passe bien la main à un service. Les contrôles d'accès répondent « oui » ici :
 * les refus sont testés par ApplicationExceptionHandlerTest et par les tests de sécurité S1 / S2.
 */
class RoutesControleursTest {

    static final String MOT_DE_PASSE = "{\"oldPassword\":\"Ancien1pass\",\"newPassword\":\"Nouveau1pass\",\"confirmPassword\":\"Nouveau1pass\"}";
    static final String CONSULTATION = "{\"details\":\"Besoin d'aide pour la TVA\",\"budget\":100,\"draftStatus\":\"SARL\",\"subject\":\"TVA\"}";
    static final String DOMICILIATION = "{\"cin\":\"11234567\",\"denomination\":\"Société Test\",\"pack\":\"p1\",\"paymentMode\":\"Quarter\",\"companyStatus\":\"In Process\",\"oldLegalForm\":\"Corporation\"}";
    static final String OBJECTION = "{\"objectionArgument\":\"Prix trop élevé\"}";
    static final String BLOG = "{\"title\":\"Titre\",\"content\":\"Contenu\"}";
    static final String PACK = "{\"designation\":\"Pack\",\"price\":100,\"description\":\"Description\"}";
    static final String FAQ = "{\"question\":\"Question ?\",\"answer\":\"Réponse\"}";
    static final String CATEGORIE = "{\"name\":\"Fiscalité\"}";
    static final String PROFIL = "{\"firstName\":\"Rim\",\"lastName\":\"Ben Salah\",\"phoneNumber\":\"22123456\"}";
    static final String PROFIL_ADMIN = "{\"username\":\"admin\"}";
    static final String PRIX = "{\"price\":100}";
    static final String INSCRIPTION = "{\"email\":\"a@test.tn\",\"pwd\":\"Motdepasse1\",\"firstName\":\"Rim\",\"lastName\":\"Ben Salah\",\"phoneNumber\":\"22123456\",\"birthDate\":\"1990-01-01\"}";
    static final String CONNEXION = "{\"email\":\"a@test.tn\",\"pwd\":\"Motdepasse1\"}";
    static final String RENOMMER = "{\"name\":\"document.pdf\"}";
    static final String RESERVATION = "{\"room_id\":\"r1\",\"slots\":[]}";
    static final String SALLE = "{\"name\":\"Salle A\",\"nbrPlaces\":4,\"equipments\":[\"projecteur\"]}";
    static final String VIDE = "{}";
    static final String PDF = "application/pdf";
    static final String IMAGE_PNG = "image/png";

    static MockMultipartFile fichier(String nom, String type) {
        return new MockMultipartFile(nom, nom + (PDF.equals(type) ? ".pdf" : ".png"), type, new byte[]{1, 2, 3});
    }

    static MockMultipartFile json(String nom, String contenu) {
        return new MockMultipartFile(nom, "", MediaType.APPLICATION_JSON_VALUE, contenu.getBytes(StandardCharsets.UTF_8));
    }

    static Stream<Arguments> routes() {
        return Stream.of(
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs", get("/api/accountants/blogs")),
                Arguments.of(AccountantBlogController.class, "POST /api/accountants/blogs", multipart(HttpMethod.POST, "/api/accountants/blogs").file(json("blog", BLOG)).file(fichier("image", IMAGE_PNG))),
                Arguments.of(AccountantBlogController.class, "PUT /api/accountants/blogs/x1", multipart(HttpMethod.PUT, "/api/accountants/blogs/x1").file(json("blog", BLOG)).file(fichier("image", IMAGE_PNG))),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/x1", get("/api/accountants/blogs/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/category/x1", get("/api/accountants/blogs/category/x1")),
                Arguments.of(AccountantBlogController.class, "DELETE /api/accountants/blogs/x1", delete("/api/accountants/blogs/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/faqs/x1", get("/api/accountants/faqs/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/faqs", get("/api/accountants/faqs")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs-accountant", get("/api/accountants/blogs-accountant")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/save/x1", get("/api/accountants/blogs/save/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/unsave/x1", get("/api/accountants/blogs/unsave/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/saved-blogs", get("/api/accountants/saved-blogs")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blog-categories", get("/api/accountants/blog-categories")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/archive/x1", get("/api/accountants/blogs/archive/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs/unarchive/x1", get("/api/accountants/blogs/unarchive/x1")),
                Arguments.of(AccountantBlogController.class, "GET /api/accountants/blogs-archived", get("/api/accountants/blogs-archived")),
                Arguments.of(AccountantConsultationController.class, "PUT /api/accountants/consultation-requests/accept/x1", put("/api/accountants/consultation-requests/accept/x1")),
                Arguments.of(AccountantConsultationController.class, "PUT /api/accountants/consultation-requests/reject/x1", put("/api/accountants/consultation-requests/reject/x1")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/consultation-requests", get("/api/accountants/consultation-requests")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/consultation-requests/accepted-or-rejected", get("/api/accountants/consultation-requests/accepted-or-rejected")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/consultation-requests/in-progress", get("/api/accountants/consultation-requests/in-progress")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/consultation-requests/accepted", get("/api/accountants/consultation-requests/accepted")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/consultation-requests/rejected", get("/api/accountants/consultation-requests/rejected")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/all-chats", get("/api/accountants/all-chats")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/all-chats/x1", get("/api/accountants/all-chats/x1")),
                Arguments.of(AccountantConsultationController.class, "GET /api/accountants/chat/messages/x1", get("/api/accountants/chat/messages/x1")),
                Arguments.of(AccountantController.class, "GET /api/accountants/a@test.tn", get("/api/accountants/a@test.tn")),
                Arguments.of(AccountantController.class, "PUT /api/accountants/update-profile/x1", multipart(HttpMethod.PUT, "/api/accountants/update-profile/x1").file(fichier("image", PDF)).file(json("updateRequest", PROFIL))),
                Arguments.of(AccountantController.class, "PUT /api/accountants/change-password/x1", put("/api/accountants/change-password/x1").contentType(MediaType.APPLICATION_JSON).content(MOT_DE_PASSE)),
                Arguments.of(AdminBlogController.class, "POST /api/admin/blog-categories", post("/api/admin/blog-categories").contentType(MediaType.APPLICATION_JSON).content(CATEGORIE)),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blog-categories/x1", get("/api/admin/blog-categories/x1")),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blog-categories", get("/api/admin/blog-categories")),
                Arguments.of(AdminBlogController.class, "PUT /api/admin/blog-categories/x1", put("/api/admin/blog-categories/x1").contentType(MediaType.APPLICATION_JSON).content(CATEGORIE)),
                Arguments.of(AdminBlogController.class, "DELETE /api/admin/blog-categories/x1", delete("/api/admin/blog-categories/x1")),
                Arguments.of(AdminBlogController.class, "POST /api/admin/blogs", multipart(HttpMethod.POST, "/api/admin/blogs").file(json("blog", BLOG)).file(fichier("image", IMAGE_PNG))),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs/x1", get("/api/admin/blogs/x1")),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs", get("/api/admin/blogs")),
                Arguments.of(AdminBlogController.class, "PUT /api/admin/blogs/x1", multipart(HttpMethod.PUT, "/api/admin/blogs/x1").file(json("blog", BLOG)).file(fichier("image", IMAGE_PNG))),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs/archive/x1", get("/api/admin/blogs/archive/x1")),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs/unarchive/x1", get("/api/admin/blogs/unarchive/x1")),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs-archived", get("/api/admin/blogs-archived")),
                Arguments.of(AdminBlogController.class, "DELETE /api/admin/blogs/x1", delete("/api/admin/blogs/x1")),
                Arguments.of(AdminBlogController.class, "GET /api/admin/blogs-admin", get("/api/admin/blogs-admin")),
                Arguments.of(AdminCatalogueController.class, "POST /api/admin/packs", post("/api/admin/packs").contentType(MediaType.APPLICATION_JSON).content(PACK)),
                Arguments.of(AdminCatalogueController.class, "PUT /api/admin/packs/x1", put("/api/admin/packs/x1").contentType(MediaType.APPLICATION_JSON).content(PACK)),
                Arguments.of(AdminCatalogueController.class, "DELETE /api/admin/packs/x1", delete("/api/admin/packs/x1")),
                Arguments.of(AdminCatalogueController.class, "GET /api/admin/packs/x1", get("/api/admin/packs/x1")),
                Arguments.of(AdminCatalogueController.class, "GET /api/admin/packs", get("/api/admin/packs")),
                Arguments.of(AdminCatalogueController.class, "POST /api/admin/faqs", post("/api/admin/faqs").contentType(MediaType.APPLICATION_JSON).content(FAQ)),
                Arguments.of(AdminCatalogueController.class, "GET /api/admin/faqs/x1", get("/api/admin/faqs/x1")),
                Arguments.of(AdminCatalogueController.class, "GET /api/admin/faqs", get("/api/admin/faqs")),
                Arguments.of(AdminCatalogueController.class, "PUT /api/admin/faqs/x1", put("/api/admin/faqs/x1").contentType(MediaType.APPLICATION_JSON).content(FAQ)),
                Arguments.of(AdminCatalogueController.class, "DELETE /api/admin/faqs/x1", delete("/api/admin/faqs/x1")),
                Arguments.of(AdminController.class, "PUT /api/admin/update-profile/x1", multipart(HttpMethod.PUT, "/api/admin/update-profile/x1").file(fichier("image", PDF)).file(json("updateRequest", PROFIL_ADMIN))),
                Arguments.of(AdminController.class, "PUT /api/admin/clients/archive/x1", put("/api/admin/clients/archive/x1")),
                Arguments.of(AdminController.class, "PUT /api/admin/clients/unarchive/x1", put("/api/admin/clients/unarchive/x1")),
                Arguments.of(AdminController.class, "GET /api/admin/a@test.tn", get("/api/admin/a@test.tn")),
                Arguments.of(AdminController.class, "GET /api/admin/clients", get("/api/admin/clients")),
                Arguments.of(AdminController.class, "GET /api/admin/clients/archived", get("/api/admin/clients/archived")),
                Arguments.of(AdminController.class, "GET /api/admin/accountants", get("/api/admin/accountants")),
                Arguments.of(AdminController.class, "DELETE /api/admin/delete/a@test.tn", delete("/api/admin/delete/a@test.tn")),
                Arguments.of(AdminDocumentController.class, "POST /api/admin/company-creation/documents", multipart(HttpMethod.POST, "/api/admin/company-creation/documents").file(fichier("file", PDF))),
                Arguments.of(AdminDocumentController.class, "PUT /api/admin/company-creation/documents/rename-file/x1", put("/api/admin/company-creation/documents/rename-file/x1").contentType(MediaType.APPLICATION_JSON).content(RENOMMER)),
                Arguments.of(AdminDocumentController.class, "PUT /api/admin/company-creation/documents/update-file/x1", multipart(HttpMethod.PUT, "/api/admin/company-creation/documents/update-file/x1").file(fichier("file", PDF))),
                Arguments.of(AdminDocumentController.class, "GET /api/admin/company-creation/documents", get("/api/admin/company-creation/documents")),
                Arguments.of(AdminDocumentController.class, "GET /api/admin/company-creation/documents/x1", get("/api/admin/company-creation/documents/x1")),
                Arguments.of(AdminDocumentController.class, "DELETE /api/admin/company-creation/documents/x1", delete("/api/admin/company-creation/documents/x1")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-requests", get("/api/admin/domiciliation-requests")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-requests/in-progress", get("/api/admin/domiciliation-requests/in-progress")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-requests/accepted", get("/api/admin/domiciliation-requests/accepted")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-requests/rejected", get("/api/admin/domiciliation-requests/rejected")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-requests/x1", get("/api/admin/domiciliation-requests/x1")),
                Arguments.of(AdminDomiciliationController.class, "POST /api/admin/domiciliation-requests/response-admin/accept/x1", multipart(HttpMethod.POST, "/api/admin/domiciliation-requests/response-admin/accept/x1").file(fichier("draftContract", PDF))),
                Arguments.of(AdminDomiciliationController.class, "POST /api/admin/domiciliation-requests/add-patente/x1", multipart(HttpMethod.POST, "/api/admin/domiciliation-requests/add-patente/x1").file(fichier("patente", PDF))),
                Arguments.of(AdminDomiciliationController.class, "POST /api/admin/domiciliation-requests/add-contract/x1", multipart(HttpMethod.POST, "/api/admin/domiciliation-requests/add-contract/x1").file(fichier("contract", PDF))),
                Arguments.of(AdminDomiciliationController.class, "POST /api/admin/domiciliation-requests/add-existence-declaration/x1", multipart(HttpMethod.POST, "/api/admin/domiciliation-requests/add-existence-declaration/x1").file(fichier("ed", PDF))),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/response-admin/x1", get("/api/admin/response-admin/x1")),
                Arguments.of(AdminDomiciliationController.class, "POST /api/admin/domiciliation-requests/response-admin/reject/x1", post("/api/admin/domiciliation-requests/response-admin/reject/x1")),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliation-request/client-response/x1", get("/api/admin/domiciliation-request/client-response/x1")),
                Arguments.of(AdminDomiciliationController.class, "PUT /api/admin/domiciliation-request/deadline/change-price/x1", put("/api/admin/domiciliation-request/deadline/change-price/x1").contentType(MediaType.APPLICATION_JSON).content(PRIX)),
                Arguments.of(AdminDomiciliationController.class, "GET /api/admin/domiciliations-documents", get("/api/admin/domiciliations-documents")),
                Arguments.of(AdminReportingController.class, "POST /api/admin/deadlines-filter", post("/api/admin/deadlines-filter").contentType(MediaType.APPLICATION_JSON).content(VIDE)),
                Arguments.of(AdminReportingController.class, "GET /api/admin/deadlines", get("/api/admin/deadlines")),
                Arguments.of(AdminReportingController.class, "GET /api/admin/client-deadlines/x1", get("/api/admin/client-deadlines/x1")),
                Arguments.of(AdminReportingController.class, "GET /api/admin/reporting/packs", get("/api/admin/reporting/packs")),
                Arguments.of(AdminReportingController.class, "GET /api/admin/reporting/capitaux", get("/api/admin/reporting/capitaux")),
                Arguments.of(AdminReportingController.class, "GET /api/admin/reporting/deadlines", get("/api/admin/reporting/deadlines")),
                Arguments.of(AdminReportingController.class, "GET /api/admin/reporting/reservations-equipments", get("/api/admin/reporting/reservations-equipments")),
                Arguments.of(AdminSalleController.class, "POST /api/admin/rooms", post("/api/admin/rooms").contentType(MediaType.APPLICATION_JSON).content(SALLE)),
                Arguments.of(AdminSalleController.class, "PUT /api/admin/rooms/x1", put("/api/admin/rooms/x1").contentType(MediaType.APPLICATION_JSON).content(SALLE)),
                Arguments.of(AdminSalleController.class, "GET /api/admin/rooms", get("/api/admin/rooms")),
                Arguments.of(AdminSalleController.class, "GET /api/admin/rooms/x1", get("/api/admin/rooms/x1")),
                Arguments.of(AdminSalleController.class, "DELETE /api/admin/rooms/x1", delete("/api/admin/rooms/x1")),
                Arguments.of(AdminSalleController.class, "GET /api/admin/reservation/accept/x1", get("/api/admin/reservation/accept/x1")),
                Arguments.of(AdminSalleController.class, "GET /api/admin/reservation/reject/x1", get("/api/admin/reservation/reject/x1")),
                Arguments.of(AdminSalleController.class, "GET /api/admin/reservations", get("/api/admin/reservations")),
                Arguments.of(AdminSalleController.class, "GET /api/admin/reservations/x1", get("/api/admin/reservations/x1")),
                Arguments.of(AuthController.class, "POST /api/auth/signup", multipart(HttpMethod.POST, "/api/auth/signup").file(fichier("image", PDF)).file(json("signupRequest", INSCRIPTION))),
                Arguments.of(AuthController.class, "POST /api/auth/login", post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(CONNEXION)),
                Arguments.of(ClientBlogController.class, "GET /api/clients/blogs/x1", get("/api/clients/blogs/x1")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/blogs/category/x1", get("/api/clients/blogs/category/x1")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/blogs", get("/api/clients/blogs")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/faqs/x1", get("/api/clients/faqs/x1")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/faqs", get("/api/clients/faqs")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/blogs/save/x1", get("/api/clients/blogs/save/x1")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/blogs/unsave/x1", get("/api/clients/blogs/unsave/x1")),
                Arguments.of(ClientBlogController.class, "GET /api/clients/saved-blogs", get("/api/clients/saved-blogs")),
                Arguments.of(ClientConsultationController.class, "POST /api/clients/consultion-request", post("/api/clients/consultion-request").contentType(MediaType.APPLICATION_JSON).content(CONSULTATION)),
                Arguments.of(ClientConsultationController.class, "DELETE /api/clients/consultion-request/x1", delete("/api/clients/consultion-request/x1")),
                Arguments.of(ClientConsultationController.class, "GET /api/clients/all-client-consultation-request", get("/api/clients/all-client-consultation-request")),
                Arguments.of(ClientConsultationController.class, "GET /api/clients/all-chats", get("/api/clients/all-chats")),
                Arguments.of(ClientConsultationController.class, "GET /api/clients/chat/messages/x1", get("/api/clients/chat/messages/x1")),
                Arguments.of(ClientController.class, "GET /api/clients/a@test.tn", get("/api/clients/a@test.tn")),
                Arguments.of(ClientController.class, "PUT /api/clients/update-profile/x1", multipart(HttpMethod.PUT, "/api/clients/update-profile/x1").file(fichier("image", PDF)).file(json("updateRequest", PROFIL))),
                Arguments.of(ClientController.class, "PUT /api/clients/change-password/x1", put("/api/clients/change-password/x1").contentType(MediaType.APPLICATION_JSON).content(MOT_DE_PASSE)),
                Arguments.of(ClientDomiciliationController.class, "DELETE /api/clients/domiciliation-request/x1", delete("/api/clients/domiciliation-request/x1")),
                Arguments.of(ClientDomiciliationController.class, "GET /api/clients/all-client-domiciliation-request", get("/api/clients/all-client-domiciliation-request")),
                Arguments.of(ClientDomiciliationController.class, "POST /api/clients/domiciliations/domiciliation-request/pp", multipart(HttpMethod.POST, "/api/clients/domiciliations/domiciliation-request/pp").file(json("domiciliation", DOMICILIATION)).file(fichier("cin", PDF)).file(fichier("denomination", PDF))),
                Arguments.of(ClientDomiciliationController.class, "POST /api/clients/domiciliations/domiciliation-request/pm/in-process", multipart(HttpMethod.POST, "/api/clients/domiciliations/domiciliation-request/pm/in-process").file(json("domiciliation", DOMICILIATION)).file(fichier("cin", PDF)).file(fichier("denomination", PDF)).file(fichier("extractRNE", PDF))),
                Arguments.of(ClientDomiciliationController.class, "POST /api/clients/domiciliations/domiciliation-request/pm/transfer", multipart(HttpMethod.POST, "/api/clients/domiciliations/domiciliation-request/pm/transfer").file(json("domiciliation", DOMICILIATION)).file(fichier("cin", PDF)).file(fichier("denomination", PDF)).file(fichier("extractRNE", PDF)).file(fichier("pvChangeAddress", PDF)).file(fichier("oldBusinessLicence", PDF)).file(fichier("oldExistenceDeclaration", PDF))),
                Arguments.of(ClientDomiciliationController.class, "GET /api/clients/domiciliation-requests/x1", get("/api/clients/domiciliation-requests/x1")),
                Arguments.of(ClientDomiciliationController.class, "POST /api/clients/domiciliation-requests/response-client/accept/x1", post("/api/clients/domiciliation-requests/response-client/accept/x1")),
                Arguments.of(ClientDomiciliationController.class, "POST /api/clients/domiciliation-requests/response-client/reject/x1", post("/api/clients/domiciliation-requests/response-client/reject/x1").contentType(MediaType.APPLICATION_JSON).content(OBJECTION)),
                Arguments.of(ClientDomiciliationController.class, "GET /api/clients/deadlines", get("/api/clients/deadlines")),
                Arguments.of(ClientDomiciliationController.class, "GET /api/clients/packs/x1", get("/api/clients/packs/x1")),
                Arguments.of(ClientDomiciliationController.class, "GET /api/clients/packs", get("/api/clients/packs")),
                Arguments.of(ClientReservationController.class, "POST /api/clients/reservations", post("/api/clients/reservations").contentType(MediaType.APPLICATION_JSON).content(RESERVATION)),
                Arguments.of(UserController.class, "GET /api/users/all-chats/x1", get("/api/users/all-chats/x1")),
                Arguments.of(UserController.class, "GET /api/users/all-chats", get("/api/users/all-chats")),
                Arguments.of(UserController.class, "GET /api/users/chat/messages/x1", get("/api/users/chat/messages/x1")),
                Arguments.of(UserController.class, "GET /api/users/blogs", get("/api/users/blogs")),
                Arguments.of(UserController.class, "GET /api/users/blogs/save/x1", get("/api/users/blogs/save/x1")),
                Arguments.of(UserController.class, "GET /api/users/blogs/unsave/x1", get("/api/users/blogs/unsave/x1")),
                Arguments.of(UserController.class, "GET /api/users/saved-blogs", get("/api/users/saved-blogs")),
                Arguments.of(UserController.class, "GET /api/users/blogs/x1", get("/api/users/blogs/x1")),
                Arguments.of(UserController.class, "GET /api/users/blogs/category/x1", get("/api/users/blogs/category/x1")),
                Arguments.of(UserController.class, "DELETE /api/users/delete/a@test.tn", delete("/api/users/delete/a@test.tn")),
                Arguments.of(UserController.class, "GET /api/users/rooms/x1", get("/api/users/rooms/x1")),
                Arguments.of(UserController.class, "POST /api/users/reservations", post("/api/users/reservations").contentType(MediaType.APPLICATION_JSON).content(RESERVATION)),
                Arguments.of(VisitorsController.class, "GET /api/visitors/company-creation/documents", get("/api/visitors/company-creation/documents")),
                Arguments.of(VisitorsController.class, "GET /api/visitors/faqs/x1", get("/api/visitors/faqs/x1")),
                Arguments.of(VisitorsController.class, "GET /api/visitors/packs", get("/api/visitors/packs")),
                Arguments.of(VisitorsController.class, "GET /api/visitors/faqs", get("/api/visitors/faqs"))
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("routes")
    void laRouteRepondEtAppelleUnService(Class<?> controleur, String route, RequestBuilder requete) throws Exception {
        List<Object> dependances = new ArrayList<>();
        Constructor<?> constructeur = controleur.getDeclaredConstructors()[0];
        Object[] arguments = new Object[constructeur.getParameterCount()];
        for (int i = 0; i < arguments.length; i++) {
            arguments[i] = mock(constructeur.getParameterTypes()[i], withSettings().defaultAnswer(new ReponsesParDefaut()));
            dependances.add(arguments[i]);
        }
        MockMvc mvc = MockMvcBuilders.standaloneSetup(constructeur.newInstance(arguments))
                .setControllerAdvice(new ApplicationExceptionHandler())
                .build();

        int statut = mvc.perform(requete).andReturn().getResponse().getStatus();

        assertTrue(statut < 500, route + " : erreur serveur " + statut);
        assertFalse(dependances.stream().allMatch(d -> mockingDetails(d).getInvocations().isEmpty()),
                route + " : aucun service appelé");
    }
}
