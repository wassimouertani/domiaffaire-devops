package com.domiaffaire.api.integration;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.repositories.UserRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.health.registry.HealthContributorRegistry;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Supervision (action 29) : l'API dit si elle est en état de servir, sans jeton et sans rien publier d'autre.
 * /actuator/health répond 200 {"status":"UP"} quand l'application et MongoDB répondent ; les autres endpoints
 * d'Actuator (env, beans, ...) ne sont ni ouverts sans jeton, ni exposés même pour un administrateur.
 */
class SanteIT extends IntegrationSupport {

    private static final String MOT_DE_PASSE = "Motdepasse1";

    @Autowired
    WebApplicationContext context;
    @Autowired
    HealthContributorRegistry contributeurs;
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
    void santeUpSansJetonEtSansDetail() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void santeUpAvecUnJetonInvalide() throws Exception {
        // Un jeton faux ne doit pas casser la supervision (même règle que les routes publiques, action 28).
        mvc.perform(get("/actuator/health").header("Authorization", "Bearer pas.un.jeton"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void laSanteInclutMongoDB() {
        // L'état global vaut DOWN si MongoDB ne répond pas : c'est ce qui rend le smoke test rouge.
        assertNotNull(contributeurs.getContributor("mongo"), "l'indicateur MongoDB doit faire partie de la santé");
    }

    @Test
    void autresEndpointsActuatorFermesSansJeton() throws Exception {
        for (String chemin : new String[]{"/actuator", "/actuator/env", "/actuator/beans", "/actuator/health/mongo"}) {
            mvc.perform(get(chemin)).andExpect(status().isForbidden());
        }
    }

    @Test
    void autresEndpointsActuatorNonExposesMemePourUnAdministrateur() throws Exception {
        String jwt = jetonAdministrateur();
        for (String chemin : new String[]{"/actuator/env", "/actuator/beans", "/actuator/configprops"}) {
            mvc.perform(get(chemin).header("Authorization", "Bearer " + jwt)).andExpect(status().isNotFound());
        }
    }

    private String jetonAdministrateur() throws Exception {
        String email = "sante-" + UUID.randomUUID() + "@test.local";
        User admin = new User();
        admin.setEmail(email);
        admin.setFirstName("Admin");
        admin.setLastName("Sante");
        admin.setPwd(passwordEncoder.encode(MOT_DE_PASSE));
        admin.setUserRole(UserRole.ADMIN);
        admin.setEnabled(true);
        userRepository.save(admin);

        String reponse = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"pwd\":\"" + MOT_DE_PASSE + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(reponse, "$.jwt");
    }
}
