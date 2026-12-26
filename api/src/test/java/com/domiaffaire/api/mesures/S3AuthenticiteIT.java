package com.domiaffaire.api.mesures;

import com.domiaffaire.api.enums.UserRole;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.security.Key;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

/**
 * S3 Authenticité (contrat qualité §3) : les 5 cas mesurés à la main à v0 (s3_tests_v0.py), rejoués à chaque PR.
 * Cas comptés : inscription comptable sans code valide (2) et jeton JWT mal signé, expiré ou sans exp (3). Cible : 100 %
 * refusés. Les contrôles ne comptent pas : ils prouvent que la route accepte un jeton valide et le bon code (sinon « tout
 * est refusé » ne voudrait rien dire), et couvrent deux autres jetons invalides.
 * Le code comptable est tiré au hasard à chaque exécution. Résultat brut : target/mesures/s3.csv.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S3AuthenticiteIT extends MesureSupport {

    private static final String CSV = "s3.csv";
    private static final String ENTETE = "cas;attendu;code_http;resultat;compte_dans_S3";
    private static final String ROUTE_PROTEGEE = "/api/users/blogs"; // rôles CLIENT et ACCOUNTANT, comme à v0
    private static final String CODE_COMPTABLE = UUID.randomUUID().toString();
    private static final String REFUSE = "refuse";
    private static final String ACCEPTE = "accepte";

    @DynamicPropertySource
    static void codeComptable(DynamicPropertyRegistry registry) {
        registry.add("ACCOUNTANT_SIGNUP_CODE", () -> CODE_COMPTABLE);
    }

    @BeforeAll
    static void nouveauFichier() {
        effacer(CSV);
    }

    // ---------- inscription comptable ----------

    @Test
    @Order(1)
    void inscriptionComptableMauvaisCode() throws Exception {
        inscription("Inscription comptable, mauvais code", "zzzz", 400, true);
    }

    @Test
    @Order(2)
    void inscriptionComptableSansCode() throws Exception {
        inscription("Inscription comptable, sans code", null, 400, true);
    }

    @Test
    @Order(3)
    void controleAncienCodePublic() throws Exception {
        inscription("Contrôle : ancien code écrit en dur à v0", "abcd", 400, false);
    }

    @Test
    @Order(4)
    void controleBonCode() throws Exception {
        inscription("Contrôle : bon code", CODE_COMPTABLE, 201, false);
    }

    // ---------- jetons JWT ----------

    @Test
    @Order(5)
    void jetonSigneAvecUneAutreCle() throws Exception {
        Key autreCle = Keys.secretKeyFor(SignatureAlgorithm.HS256);
        String jwt = jeton(client(), autreCle, dans(Duration.ofHours(1)));
        acces("Jeton signé avec une autre clé", jwt, 403, true);
    }

    @Test
    @Order(6)
    void jetonExpire() throws Exception {
        String jwt = jeton(client(), cleApi(), dans(Duration.ofHours(-1)));
        acces("Jeton expiré (signé avec la bonne clé)", jwt, 403, true);
    }

    @Test
    @Order(7)
    void jetonSansExpiration() throws Exception {
        String jwt = jeton(client(), cleApi(), null);
        acces("Jeton sans exp (signé avec la bonne clé)", jwt, 403, true);
    }

    @Test
    @Order(8)
    void controleSansJeton() throws Exception {
        acces("Contrôle : sans jeton", null, 403, false);
    }

    @Test
    @Order(9)
    void controleJetonValide() throws Exception {
        acces("Contrôle : jeton valide (obtenu par la connexion)", jeton(client()), 200, false);
    }

    /** Même fabrique que les cas 5 à 7 : leurs refus viennent bien de la clé ou de la date, pas de la fabrique. */
    @Test
    @Order(10)
    void controleJetonFabriqueValide() throws Exception {
        String jwt = jeton(client(), cleApi(), dans(Duration.ofHours(1)));
        acces("Contrôle : jeton fabriqué par le test, bonne clé et date valide", jwt, 200, false);
    }

    @Test
    @Order(11)
    void controleJetonIllisible() throws Exception {
        acces("Contrôle : jeton illisible", "Bearer pas-un-jeton", 403, false);
    }

    @Test
    @Order(12)
    void controleCompteSupprime() throws Exception {
        String email = client();
        String jwt = jeton(email);
        userRepository.delete(userRepository.findFirstByEmail(email).orElseThrow());
        acces("Contrôle : jeton valide d'un compte supprimé", jwt, 403, false);
    }

    // ---------- outils ----------

    private void inscription(String cas, String code, int attendu, boolean compte) throws Exception {
        String email = "comptable-" + UUID.randomUUID() + "@test.local";
        ObjectNode demande = json.createObjectNode()
                .put("email", email)
                .put("pwd", MOT_DE_PASSE)
                .put("firstName", "Prenom")
                .put("lastName", "Nom")
                .put("phoneNumber", "21234567")
                .put("role", UserRole.ACCOUNTANT.name());
        if (code != null) {
            demande.put("code", code);
        }

        int status = mvc.perform(multipart("/api/auth/signup")
                        .file(new MockMultipartFile("image", "a.png", MediaType.IMAGE_PNG_VALUE, new byte[]{1}))
                        .file(new MockMultipartFile("signupRequest", "", MediaType.APPLICATION_JSON_VALUE,
                                json.writeValueAsBytes(demande))))
                .andReturn().getResponse().getStatus();

        noter(cas, attendu, status, compte);
        assertEquals(attendu == 201, userRepository.findFirstByEmail(email).isPresent(),
                cas + " : présence du compte en base");
    }

    private void acces(String cas, String authorization, int attendu, boolean compte) throws Exception {
        MockHttpServletRequestBuilder requete = get(ROUTE_PROTEGEE);
        if (authorization != null) {
            requete.header("Authorization", authorization);
        }
        noter(cas, attendu, mvc.perform(requete).andReturn().getResponse().getStatus(), compte);
    }

    /** Écrit la ligne avant de vérifier : le CSV garde aussi les cas en échec. */
    private static void noter(String cas, int attendu, int status, boolean compte) {
        enregistrer(CSV, ENTETE, String.join(";", cas, resultat(attendu), String.valueOf(status), resultat(status),
                compte ? "oui" : "non (contrôle)"));
        assertEquals(attendu, status, cas);
    }

    private static String resultat(int status) {
        return status >= 200 && status < 300 ? ACCEPTE : REFUSE;
    }

    /** Crée un client et retourne son email. */
    private String client() {
        return creerCompte("client-" + UUID.randomUUID() + "@test.local", UserRole.CLIENT).getEmail();
    }

    private static String jeton(String email, Key cle, Date expiration) {
        JwtBuilder jwt = Jwts.builder().setSubject(email).setIssuedAt(dans(Duration.ofHours(-2)));
        if (expiration != null) {
            jwt.setExpiration(expiration);
        }
        return "Bearer " + jwt.signWith(cle, SignatureAlgorithm.HS256).compact();
    }

    private static Key cleApi() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(System.getenv("JWT_SECRET")));
    }

    private static Date dans(Duration duree) {
        return Date.from(Instant.now().plus(duree));
    }
}
