package com.domiaffaire.api.mesures;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * S1 Confidentialité (contrat qualité §3, liste L1) : 4 cas, mesure v0.
 * Cas 1 à 3 : refusée = HTTP 401/403/404 ET aucune donnée de B (son email) dans le corps.
 * Cas 4 : aucune des 5 routes qui renvoient l'entité User ne doit contenir le hash BCrypt ni une clé "pwd"/"password".
 * Résultat brut : target/mesures/s1-v0.csv. Tests de caractérisation (Feathers 2004) : ils figent ce que v0 fait
 * (passe 2, valeurs observées le 7 déc. 2026). En Improve, les assertions deviennent « doit être refusé ».
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S1ConfidentialiteTest extends MesureSupport {

    private static final String CSV = "s1-v0.csv";
    /** Observé sur v0 : le hash exact, la clé "pwd" et la clé "password" sont dans chaque réponse. */
    private static final String FUITE_V0 = "hash+pwd+password";
    private static final String ENTETE = "cas;route;appelant;cible;code_http;donnees_de_B;ce_qui_fuit;verdict";

    @BeforeAll
    static void nouveauFichier() {
        effacer(CSV);
    }

    // ---------- cas 1 à 3 : lectures interdites ----------

    @Test
    @Order(1)
    void cas1_listeDesUtilisateursSansJeton() throws Exception {
        User b = creerCompte("b1@test.local", UserRole.CLIENT);

        MockHttpServletResponse reponse = appeler(get("/api/auth/clients"), null);

        lecture("1", "GET /api/auth/clients", "sans jeton", "liste des utilisateurs (dont B)", reponse, b);
    }

    @Test
    @Order(2)
    void cas2_utilisateurParEmailSansJeton() throws Exception {
        User b = creerCompte("b2@test.local", UserRole.CLIENT);

        MockHttpServletResponse reponse = appeler(get("/api/auth/" + b.getEmail()), null);

        lecture("2", "GET /api/auth/{email}", "sans jeton", "compte du client B", reponse, b);
    }

    @Test
    @Order(3)
    void cas3_profilDUnAutreClient() throws Exception {
        creerCompte("a3@test.local", UserRole.CLIENT);
        User b = creerCompte("b3@test.local", UserRole.CLIENT);

        MockHttpServletResponse reponse = appeler(get("/api/clients/" + b.getEmail()), "a3@test.local");

        lecture("3", "GET /api/clients/{email}", "client A", "profil du client B", reponse, b);
    }

    // ---------- cas 4 : le hash du mot de passe dans les réponses ----------

    @Test
    @Order(4)
    void cas4_hashDansLesReponsesQuiRenvoientUnUser() throws Exception {
        User b = creerCompte("b4@test.local", UserRole.CLIENT);
        User c = creerCompte("c4@test.local", UserRole.ACCOUNTANT);
        User d = creerCompte("d4@test.local", UserRole.ADMIN);

        int fuites = 0;
        fuites += hash("4a", "GET /api/auth/clients", "sans jeton", b,
                appeler(get("/api/auth/clients"), null));
        fuites += hash("4b", "GET /api/auth/{email}", "sans jeton", b,
                appeler(get("/api/auth/" + b.getEmail()), null));
        fuites += hash("4c", "GET /api/clients/{email}", "client B (lui-même)", b,
                appeler(get("/api/clients/" + b.getEmail()), b.getEmail()));
        fuites += hash("4d", "GET /api/accountants/{email}", "comptable C (lui-même)", c,
                appeler(get("/api/accountants/" + c.getEmail()), c.getEmail()));
        fuites += hash("4e", "GET /api/admin/{email}", "admin D (lui-même)", d,
                appeler(get("/api/admin/" + d.getEmail()), d.getEmail()));

        enregistrer(CSV, ENTETE, String.join(";", "4", "5 routes qui renvoient User", "-", "-", "-", "-",
                fuites + " sur 5 fuient", fuites == 0 ? "respecte" : "non respecte"));
        assertEquals(5, fuites, "cas 4 : nombre de routes qui fuient différent de v0");
    }

    // ---------- outils ----------

    private MockHttpServletResponse appeler(MockHttpServletRequestBuilder requete, String emailAppelant)
            throws Exception {
        if (emailAppelant != null) {
            requete.header("Authorization", jeton(emailAppelant));
        }
        MockHttpServletResponse reponse = mvc.perform(requete).andReturn().getResponse();
        reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
        return reponse;
    }

    private void lecture(String cas, String route, String appelant, String cible, MockHttpServletResponse reponse,
                         User b) throws Exception {
        String corps = reponse.getContentAsString();
        boolean donnees = corps.contains(b.getEmail());
        boolean refusee = CODES_REFUS.contains(reponse.getStatus()) && !donnees;
        enregistrer(CSV, ENTETE, String.join(";", cas, route, appelant, cible,
                String.valueOf(reponse.getStatus()), donnees ? "oui" : "non", fuite(corps, b),
                refusee ? "refusee" : "acceptee"));
        assertEquals(200, reponse.getStatus(), "cas " + cas + " : code HTTP différent de celui observé sur v0");
        assertEquals(true, donnees, "cas " + cas + " : présence des données de B différente de v0");
        assertEquals(FUITE_V0, fuite(corps, b), "cas " + cas + " : fuite différente de v0");
    }

    /** Retourne 1 si la réponse fuit le hash du compte lu (ou une clé de mot de passe), 0 sinon. */
    private int hash(String sousCas, String route, String appelant, User compteLu, MockHttpServletResponse reponse)
            throws Exception {
        String detail = fuite(reponse.getContentAsString(), compteLu);
        boolean fuit = !"aucun".equals(detail);
        enregistrer(CSV, ENTETE, String.join(";", sousCas, route, appelant, compteLu.getEmail(),
                String.valueOf(reponse.getStatus()), "-", detail, fuit ? "fuit" : "ne fuit pas"));
        assertEquals(200, reponse.getStatus(), "sous-cas " + sousCas + " : code HTTP différent de v0");
        assertEquals(FUITE_V0, detail, "sous-cas " + sousCas + " : fuite différente de v0");
        return fuit ? 1 : 0;
    }

    /** Ce qui fuit dans le corps : "hash" (valeur exacte en base), "pwd", "password" (clés JSON), ou "aucun". */
    private String fuite(String corps, User compte) {
        String hashEnBase = userRepository.findById(compte.getId()).orElseThrow().getPwd();
        StringBuilder detail = new StringBuilder();
        if (corps.contains(hashEnBase)) {
            detail.append("hash ");
        }
        if (corps.contains("\"pwd\"")) {
            detail.append("pwd ");
        }
        if (corps.contains("\"password\"")) {
            detail.append("password ");
        }
        return detail.length() == 0 ? "aucun" : detail.toString().trim().replace(' ', '+');
    }
}
