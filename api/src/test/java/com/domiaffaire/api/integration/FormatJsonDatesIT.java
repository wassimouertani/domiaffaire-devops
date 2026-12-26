package com.domiaffaire.api.integration;

import com.domiaffaire.api.entities.Faq;
import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.repositories.FaqRepository;
import com.domiaffaire.api.repositories.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Fige le format JSON des dates que le client Angular sait lire, avant la mise à jour de Spring Boot (action 3) :
 * LocalDateTime en tableau [année, mois, jour, heure, minute, ...] (le client fait const [year, month, day…]),
 * java.util.Date en nombre (millisecondes). Jackson 3 écrit des chaînes ISO par défaut : ce test le détecte.
 * MockMvc est construit à la main pour ne dépendre d'aucune classe de test déplacée par Spring Boot 4.
 */
class FormatJsonDatesIT extends IntegrationSupport {

    private static final String MOT_DE_PASSE = "Motdepasse1";

    @Autowired
    WebApplicationContext context;
    @Autowired
    FaqRepository faqRepository;
    @Autowired
    UserRepository userRepository;
    @Autowired
    PasswordEncoder passwordEncoder;

    MockMvc mvc;

    @BeforeEach
    void construireMockMvc() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void localDateTimeEnTableau() throws Exception {
        Faq faq = new Faq();
        faq.setQuestion("Format des dates ?");
        faq.setAnswer("Tableau");
        faq.setCreatedAt(LocalDateTime.of(2024, 6, 7, 10, 30, 15));
        String id = faqRepository.save(faq).getId();

        mvc.perform(get("/api/visitors/faqs/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.createdAt").isArray())
                .andExpect(jsonPath("$.createdAt[0]").value(2024))
                .andExpect(jsonPath("$.createdAt[1]").value(6))
                .andExpect(jsonPath("$.createdAt[2]").value(7))
                .andExpect(jsonPath("$.createdAt[3]").value(10))
                .andExpect(jsonPath("$.createdAt[4]").value(30));
    }

    @Test
    void dateEnNombre() throws Exception {
        String email = "dates-" + UUID.randomUUID() + "@test.local";
        User user = new User();
        user.setEmail(email);
        user.setFirstName("Prenom");
        user.setLastName("Nom");
        user.setPwd(passwordEncoder.encode(MOT_DE_PASSE));
        user.setUserRole(UserRole.CLIENT);
        user.setEnabled(true);
        user.setBirthDate(new Date(946_684_800_000L)); // 2000-01-01T00:00:00Z
        userRepository.save(user);

        String reponse = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"pwd\":\"" + MOT_DE_PASSE + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String jwt = JsonPath.read(reponse, "$.jwt");

        mvc.perform(get("/api/clients/" + email).header("Authorization", "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.birthDate").value(946_684_800_000L));
    }
}
