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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * S1 Confidentialité (contrat qualité §3, liste L1) : 4 cas. Cible v1 : 4 / 4 refusés (mesure v0 : 0 / 4).
 * Cas 1 à 3 : refusée = HTTP 401/403/404 ET aucune donnée de B (son email) dans le corps.
 * Cas 4 : aucune des 5 routes qui renvoient l'entité User ne doit contenir le hash BCrypt ni une clé "pwd"/"password".
 * Résultat brut : target/mesures/s1.csv. Sur v0, ces tests figeaient le comportement observé (caractérisation, Feathers 2004) ;
 * depuis l'action 11, ils vérifient la cible du contrat : chaque lecture interdite est refusée.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class S1ConfidentialiteIT extends MesureSupport {

    private static final String CSV = "s1.csv";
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
        assertEquals(0, fuites, "cas 4 : des réponses fuient encore le mot de passe");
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
        assertTrue(refusee, "cas " + cas + " : lecture interdite acceptée (code " + reponse.getStatus() + ")");
    }

    /** Retourne 1 si la réponse fuit le hash du compte lu (ou une clé de mot de passe), 0 sinon. */
    private int hash(String sousCas, String route, String appelant, User compteLu, MockHttpServletResponse reponse)
            throws Exception {
        String detail = fuite(reponse.getContentAsString(), compteLu);
        boolean fuit = !"aucun".equals(detail);
        enregistrer(CSV, ENTETE, String.join(";", sousCas, route, appelant, compteLu.getEmail(),
                String.valueOf(reponse.getStatus()), "-", detail, fuit ? "fuit" : "ne fuit pas"));
        assertEquals("aucun", detail, "sous-cas " + sousCas + " : la réponse fuit encore " + detail);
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
