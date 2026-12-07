package com.domiaffaire.api.mesures;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import com.domiaffaire.api.repositories.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.MongoDBContainer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * Base commune des tests de mesure (S1, S2) sur v0.
 * Lance l'application entière (MockMvc + sécurité Spring + filtre JWT) sur une base MongoDB vide dans un conteneur.
 * Le jeton JWT est signé avec la variable d'environnement JWT_SECRET (lue par JwtUtil), à définir avant mvnw test.
 */
@SpringBootTest(properties = {
        "LINK=http://localhost/introspection-non-utilisee",
        "GOOGLE_CLIENT_ID=test",
        "GOOGLE_CLIENT_SECRET=test"
})
@AutoConfigureMockMvc
abstract class MesureSupport {

    static final String MOT_DE_PASSE = "Motdepasse1";
    static final Set<Integer> CODES_REFUS = Set.of(401, 403, 404);

    /**
     * Un seul conteneur pour toutes les classes de mesure (modèle « singleton container » de Testcontainers) :
     * Spring garde le même contexte d'une classe à l'autre, il doit donc garder la même base.
     * Le conteneur est arrêté à la fin de la JVM par Testcontainers (Ryuk).
     */
    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:6.0");

    static {
        MONGO.start();
    }

    @DynamicPropertySource
    static void mongo(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.host", MONGO::getHost);
        registry.add("spring.data.mongodb.port", () -> MONGO.getMappedPort(27017));
    }

    @BeforeAll
    static void verifierSecretJwt() {
        assertNotNull(System.getenv("JWT_SECRET"),
                "Définir JWT_SECRET (clé Base64 d'au moins 256 bits) avant de lancer les tests");
    }

    @Autowired
    MockMvc mvc;

    @Autowired
    UserRepository userRepository;

    final ObjectMapper json = new ObjectMapper();

    /** Crée un compte actif directement en base, avec un mot de passe haché comme dans AuthServiceImpl. */
    User creerCompte(String email, UserRole role) {
        User user = new User();
        user.setEmail(email);
        user.setFirstName("Prenom");
        user.setLastName("Nom");
        user.setPhoneNumber("21234567");
        user.setPwd(new BCryptPasswordEncoder().encode(MOT_DE_PASSE));
        user.setUserRole(role);
        user.setEnabled(true);
        return userRepository.save(user);
    }

    /** Obtient un vrai jeton par la route de connexion de l'application. */
    String jeton(String email) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"pwd\":\"" + MOT_DE_PASSE + "\"}"))
                .andReturn();
        JsonNode body = json.readTree(result.getResponse().getContentAsString());
        return "Bearer " + body.get("jwt").asText();
    }

    static String verdict(int status, boolean objetModifie) {
        return CODES_REFUS.contains(status) && !objetModifie ? "refusee" : "acceptee";
    }

    /** Écrit une ligne dans target/mesures/<fichier> (passe 1 : on constate, sans juger). */
    static void enregistrer(String fichier, String entete, String ligne) {
        try {
            Path path = Path.of("target", "mesures", fichier);
            Files.createDirectories(path.getParent());
            if (!Files.exists(path)) {
                Files.writeString(path, entete + System.lineSeparator(), StandardCharsets.UTF_8);
            }
            Files.writeString(path, ligne + System.lineSeparator(), StandardCharsets.UTF_8, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'écrire " + fichier, e);
        }
    }

    static void effacer(String fichier) {
        try {
            Files.deleteIfExists(Path.of("target", "mesures", fichier));
        } catch (IOException e) {
            throw new IllegalStateException("Impossible d'effacer " + fichier, e);
        }
    }
}
