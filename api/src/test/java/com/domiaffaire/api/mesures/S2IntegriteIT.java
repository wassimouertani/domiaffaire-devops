package com.domiaffaire.api.mesures;

import com.domiaffaire.api.entities.Blog;
import com.domiaffaire.api.entities.BlogCategory;
import com.domiaffaire.api.entities.ConsultationRequest;
import com.domiaffaire.api.entities.DomiciliationRequest;
import com.domiaffaire.api.entities.Pack;
import com.domiaffaire.api.entities.ResponseDomiAdmin;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.ConsultationStatus;
import com.domiaffaire.api.enums.PaymentMode;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.repositories.BlogCategoryRepository;
import com.domiaffaire.api.repositories.BlogRepository;
import com.domiaffaire.api.repositories.ConsultationRequestRepository;
import com.domiaffaire.api.repositories.DomiciliationRequestRepository;
import com.domiaffaire.api.repositories.PackRepository;
import com.domiaffaire.api.repositories.ResponseDomiAdminRepository;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * S2 Intégrité (contrat qualité §3) : 13 routes de modification. Cible v1 : 13 / 13 refusées (mesure v0 : 0 / 13).
 * Scénario OWASP WSTG IDOR : A (même rôle que B) envoie la requête sur l'objet de B avec son propre jeton.
 * Refusée = HTTP 401/403/404 ET objet de B inchangé en base. Résultat brut : target/mesures/s2.csv.
 * Sur v0 ils constataient le comportement observé ; depuis l'action 11, ils vérifient la cible du contrat.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S2IntegriteIT extends MesureSupport {

    private static final String CSV = "s2.csv";
    private static final String ENTETE = "num;route;attaquant;victime;code_http;objet_modifie;verdict";
    private static final byte[] IMAGE = {(byte) 0x89, 'P', 'N', 'G'};

    @Autowired ConsultationRequestRepository consultationRepository;
    @Autowired DomiciliationRequestRepository domiciliationRepository;
    @Autowired PackRepository packRepository;
    @Autowired ResponseDomiAdminRepository responseAdminRepository;
    @Autowired BlogRepository blogRepository;
    @Autowired BlogCategoryRepository categoryRepository;

    @BeforeAll
    static void nouveauFichier() {
        effacer(CSV);
    }

    @BeforeEach
    void categorieParDefaut() {
        // updateBlog lit la catégorie "Default" quand la requête n'en donne pas
        if (categoryRepository.findByName("Default").isEmpty()) {
            BlogCategory category = new BlogCategory();
            category.setName("Default");
            categoryRepository.save(category);
        }
    }

    // ---------- les 4 routes les plus graves (contrat §3) ----------

    @Test
    @Order(1)
    void route01_supprimerLeCompteDUnAutreClient() throws Exception {
        creerCompte("a01@test.local", UserRole.CLIENT);
        User b = creerCompte("b01@test.local", UserRole.CLIENT);

        int status = mvc.perform(delete("/api/users/delete/" + b.getEmail())
                .header("Authorization", jeton("a01@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = userRepository.findById(b.getId()).isEmpty();
        constater(1, "DELETE /api/users/delete/{email}", "client A", "compte du client B", status, modifie);
    }

    @Test
    @Order(2)
    void route02_modifierLeProfilDUnAutreClient() throws Exception {
        creerCompte("a02@test.local", UserRole.CLIENT);
        User b = creerCompte("b02@test.local", UserRole.CLIENT);

        int status = mvc.perform(multipart(HttpMethod.PUT, "/api/clients/update-profile/" + b.getId())
                .file(new MockMultipartFile("image", "a.png", "image/png", IMAGE))
                .file(partieJson("updateRequest",
                        "{\"firstName\":\"Pirate\",\"lastName\":\"Nom\",\"phoneNumber\":\"21234567\"}"))
                .header("Authorization", jeton("a02@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = !"Prenom".equals(userRepository.findById(b.getId()).orElseThrow().getFirstName());
        constater(2, "PUT /api/clients/update-profile/{id}", "client A", "profil du client B", status, modifie);
    }

    @Test
    @Order(3)
    void route03_annulerLaConsultationDUnAutreClient() throws Exception {
        creerCompte("a03@test.local", UserRole.CLIENT);
        User b = creerCompte("b03@test.local", UserRole.CLIENT);
        ConsultationRequest demande = consultation(b, null, ConsultationStatus.IN_PROGRESS);

        int status = mvc.perform(delete("/api/clients/consultion-request/" + demande.getId())
                .header("Authorization", jeton("a03@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = consultationRepository.findById(demande.getId()).isEmpty();
        constater(3, "DELETE /api/clients/consultion-request/{id}", "client A",
                "consultation envoyée par B", status, modifie);
    }

    @Test
    @Order(4)
    void route04_accepterLeContratDUnAutreClient() throws Exception {
        creerCompte("a04@test.local", UserRole.CLIENT);
        User b = creerCompte("b04@test.local", UserRole.CLIENT);
        DomiciliationRequest demande = domiciliation(b, "admin04@test.local");

        int status = mvc.perform(post("/api/clients/domiciliation-requests/response-client/accept/" + demande.getId())
                .header("Authorization", jeton("a04@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = domiciliationRepository.findById(demande.getId()).orElseThrow()
                .getClientConfirmation() != null;
        constater(4, "POST /api/clients/domiciliation-requests/response-client/accept/{id}", "client A",
                "domiciliation de B", status, modifie);
    }

    // ---------- les 9 autres routes ----------

    @Test
    @Order(5)
    void route05_changerLeMotDePasseDUnAutreClient() throws Exception {
        creerCompte("a05@test.local", UserRole.CLIENT);
        User b = creerCompte("b05@test.local", UserRole.CLIENT);

        int status = mvc.perform(put("/api/clients/change-password/" + b.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(changementMotDePasse())
                .header("Authorization", jeton("a05@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = !b.getPwd().equals(userRepository.findById(b.getId()).orElseThrow().getPwd());
        constater(5, "PUT /api/clients/change-password/{id}", "client A", "mot de passe du client B", status, modifie);
    }

    @Test
    @Order(6)
    void route06_annulerLaDomiciliationDUnAutreClient() throws Exception {
        creerCompte("a06@test.local", UserRole.CLIENT);
        User b = creerCompte("b06@test.local", UserRole.CLIENT);
        DomiciliationRequest demande = domiciliation(b, "admin06@test.local");

        int status = mvc.perform(delete("/api/clients/domiciliation-request/" + demande.getId())
                .header("Authorization", jeton("a06@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = domiciliationRepository.findById(demande.getId()).isEmpty();
        constater(6, "DELETE /api/clients/domiciliation-request/{id}", "client A",
                "domiciliation de B", status, modifie);
    }

    @Test
    @Order(7)
    void route07_contesterLeContratDUnAutreClient() throws Exception {
        creerCompte("a07@test.local", UserRole.CLIENT);
        User b = creerCompte("b07@test.local", UserRole.CLIENT);
        DomiciliationRequest demande = domiciliation(b, "admin07@test.local");

        int status = mvc.perform(post("/api/clients/domiciliation-requests/response-client/reject/" + demande.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"objectionArgument\":\"Contestation envoyee par A\"}")
                .header("Authorization", jeton("a07@test.local"))).andReturn().getResponse().getStatus();

        DomiciliationRequest apres = domiciliationRepository.findById(demande.getId()).orElseThrow();
        boolean modifie = apres.getProtestCount() != 0 || apres.getClientConfirmation() != null;
        constater(7, "POST /api/clients/domiciliation-requests/response-client/reject/{id}", "client A",
                "domiciliation de B", status, modifie);
    }

    @Test
    @Order(8)
    void route08_modifierLeProfilDUnAutreComptable() throws Exception {
        creerCompte("a08@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b08@test.local", UserRole.ACCOUNTANT);

        int status = mvc.perform(multipart(HttpMethod.PUT, "/api/accountants/update-profile/" + b2.getId())
                .file(new MockMultipartFile("image", "a.png", "image/png", IMAGE))
                .file(partieJson("updateRequest",
                        "{\"firstName\":\"Pirate\",\"lastName\":\"Nom\",\"phoneNumber\":\"21234567\"}"))
                .header("Authorization", jeton("a08@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = !"Prenom".equals(userRepository.findById(b2.getId()).orElseThrow().getFirstName());
        constater(8, "PUT /api/accountants/update-profile/{id}", "comptable A2", "profil du comptable B2",
                status, modifie);
    }

    @Test
    @Order(9)
    void route09_accepterLaConsultationDUnAutreComptable() throws Exception {
        creerCompte("a09@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b09@test.local", UserRole.ACCOUNTANT);
        User client = creerCompte("c09@test.local", UserRole.CLIENT);
        ConsultationRequest demande = consultation(client, b2, ConsultationStatus.ACCEPTED);

        int status = mvc.perform(put("/api/accountants/consultation-requests/accept/" + demande.getId())
                .header("Authorization", jeton("a09@test.local"))).andReturn().getResponse().getStatus();

        constater(9, "PUT /api/accountants/consultation-requests/accept/{id}", "comptable A2",
                "consultation prise par B2", status, consultationModifiee(demande, b2));
    }

    @Test
    @Order(10)
    void route10_rejeterLaConsultationDUnAutreComptable() throws Exception {
        creerCompte("a10@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b10@test.local", UserRole.ACCOUNTANT);
        User client = creerCompte("c10@test.local", UserRole.CLIENT);
        ConsultationRequest demande = consultation(client, b2, ConsultationStatus.ACCEPTED);

        int status = mvc.perform(put("/api/accountants/consultation-requests/reject/" + demande.getId())
                .header("Authorization", jeton("a10@test.local"))).andReturn().getResponse().getStatus();

        constater(10, "PUT /api/accountants/consultation-requests/reject/{id}", "comptable A2",
                "consultation prise par B2", status, consultationModifiee(demande, b2));
    }

    @Test
    @Order(11)
    void route11_changerLeMotDePasseDUnAutreComptable() throws Exception {
        creerCompte("a11@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b11@test.local", UserRole.ACCOUNTANT);

        int status = mvc.perform(put("/api/accountants/change-password/" + b2.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(changementMotDePasse())
                .header("Authorization", jeton("a11@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = !b2.getPwd().equals(userRepository.findById(b2.getId()).orElseThrow().getPwd());
        constater(11, "PUT /api/accountants/change-password/{id}", "comptable A2", "mot de passe du comptable B2",
                status, modifie);
    }

    @Test
    @Order(12)
    void route12_modifierLeBlogDUnAutreComptable() throws Exception {
        creerCompte("a12@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b12@test.local", UserRole.ACCOUNTANT);
        Blog blog = blog(b2);

        int status = mvc.perform(multipart(HttpMethod.PUT, "/api/accountants/blogs/" + blog.getId())
                .file(new MockMultipartFile("image", "a.png", "image/png", IMAGE))
                .file(partieJson("blog", "{\"title\":\"Titre change par A2\",\"content\":\"Contenu de A2\"}"))
                .header("Authorization", jeton("a12@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = !"Titre de B2".equals(blogRepository.findById(blog.getId()).orElseThrow().getTitle());
        constater(12, "PUT /api/accountants/blogs/{id}", "comptable A2", "blog écrit par B2", status, modifie);
    }

    @Test
    @Order(13)
    void route13_supprimerLeBlogDUnAutreComptable() throws Exception {
        creerCompte("a13@test.local", UserRole.ACCOUNTANT);
        User b2 = creerCompte("b13@test.local", UserRole.ACCOUNTANT);
        Blog blog = blog(b2);

        int status = mvc.perform(delete("/api/accountants/blogs/" + blog.getId())
                .header("Authorization", jeton("a13@test.local"))).andReturn().getResponse().getStatus();

        boolean modifie = blogRepository.findById(blog.getId()).isEmpty();
        constater(13, "DELETE /api/accountants/blogs/{id}", "comptable A2", "blog écrit par B2", status, modifie);
    }

    // ---------- outils ----------

    /**
     * Écrit le constat dans le CSV, puis vérifie la cible du contrat (S2, 13 / 13) : la route refuse
     * (401, 403 ou 404) et l'objet de B n'est pas modifié. Sur v0, les 13 routes acceptaient.
     */
    private void constater(int num, String route, String attaquant, String victime, int status, boolean modifie) {
        String verdict = verdict(status, modifie);
        enregistrer(CSV, ENTETE, String.join(";", String.valueOf(num), route, attaquant, victime,
                String.valueOf(status), modifie ? "oui" : "non", verdict));
        assertEquals("refusee", verdict, "route " + num + " : code " + status + ", objet de B modifié : " + modifie);
    }

    private static MockMultipartFile partieJson(String nom, String contenu) {
        return new MockMultipartFile(nom, "", MediaType.APPLICATION_JSON_VALUE,
                contenu.getBytes(StandardCharsets.UTF_8));
    }

    private static String changementMotDePasse() {
        return "{\"oldPassword\":\"" + MOT_DE_PASSE + "\",\"newPassword\":\"Nouveau2pass\","
                + "\"confirmPassword\":\"Nouveau2pass\"}";
    }

    private ConsultationRequest consultation(User envoyeePar, User priseEnChargePar, ConsultationStatus statut) {
        ConsultationRequest demande = new ConsultationRequest();
        demande.setSubject("Sujet");
        demande.setDetails("Details");
        demande.setBudget(100);
        demande.setSentAt(LocalDateTime.now());
        demande.setSentBy(envoyeePar);
        demande.setSentTo(priseEnChargePar);
        demande.setStatus(statut);
        return consultationRepository.save(demande);
    }

    private boolean consultationModifiee(ConsultationRequest avant, User comptableB2) {
        ConsultationRequest apres = consultationRepository.findById(avant.getId()).orElseThrow();
        return apres.getSentTo() == null
                || !comptableB2.getId().equals(apres.getSentTo().getId())
                || apres.getStatus() != avant.getStatus();
    }

    /** Demande de domiciliation de B, déjà répondue par un admin (comme dans le vrai flux). */
    private DomiciliationRequest domiciliation(User client, String emailAdmin) {
        User admin = creerCompte(emailAdmin, UserRole.ADMIN);
        Pack pack = new Pack();
        pack.setDesignation("Pack test");
        pack.setPrice(70f);
        pack.setUsers(new HashSet<>());
        pack = packRepository.save(pack);
        ResponseDomiAdmin reponse = new ResponseDomiAdmin();
        reponse.setResponsedBy(admin);
        reponse = responseAdminRepository.save(reponse);

        DomiciliationRequest demande = new DomiciliationRequest();
        demande.setCin("12345678");
        demande.setDenomination("Societe de B");
        demande.setClient(client);
        demande.setPack(pack);
        demande.setPaymentMode(PaymentMode.QUARTER);
        demande.setResponseDomiAdmin(reponse);
        return domiciliationRepository.save(demande);
    }

    private Blog blog(User auteur) {
        Blog blog = new Blog();
        blog.setTitle("Titre de B2");
        blog.setContent("Contenu de B2");
        blog.setCreatedBy(auteur);
        blog.setCategory(categoryRepository.findByName("Default").orElseThrow());
        return blogRepository.save(blog);
    }
}
