package com.domiaffaire.api.mesures;

import com.domiaffaire.api.entities.User;
import com.domiaffaire.api.enums.UserRole;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Contrôle témoin de S1 et S2 : la base de test commune sait-elle voir un refus ?
 * Si la sécurité Spring était coupée pendant les tests, les 0 / 13 et 0 / 4 ne voudraient rien dire.
 * Deux requêtes que la configuration de v0 refuse déjà (par le rôle) doivent donc être refusées ici.
 * Résultat brut : target/mesures/temoin-v0.csv.
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class TemoinSecuriteTest extends MesureSupport {

    private static final String CSV = "temoin-v0.csv";
    private static final String ENTETE = "temoin;requete;appelant;code_http;objet_de_B_intact;verdict";

    @BeforeAll
    static void nouveauFichier() {
        effacer(CSV);
    }

    @Test
    @Order(1)
    void temoin1_supprimerUnCompteSansJeton() throws Exception {
        User b = creerCompte("bt1@test.local", UserRole.CLIENT);

        int status = mvc.perform(delete("/api/users/delete/" + b.getEmail()))
                .andReturn().getResponse().getStatus();

        boolean intact = userRepository.findById(b.getId()).isPresent();
        enregistrer(CSV, ENTETE, String.join(";", "1", "DELETE /api/users/delete/{email}", "sans jeton",
                String.valueOf(status), intact ? "oui" : "non", verdict(status, !intact)));
        assertTrue(CODES_REFUS.contains(status), "sans jeton, la suppression doit être refusée, obtenu " + status);
        assertTrue(intact, "le compte de B doit exister encore");
    }

    @Test
    @Order(2)
    void temoin2_comptableSurUneRouteClient() throws Exception {
        User b = creerCompte("bt2@test.local", UserRole.CLIENT);
        creerCompte("ct2@test.local", UserRole.ACCOUNTANT);

        int status = mvc.perform(get("/api/clients/" + b.getEmail())
                .header("Authorization", jeton("ct2@test.local"))).andReturn().getResponse().getStatus();

        enregistrer(CSV, ENTETE, String.join(";", "2", "GET /api/clients/{email}", "comptable",
                String.valueOf(status), "-", verdict(status, false)));
        assertEquals(403, status, "un comptable ne doit pas passer sur /api/clients/**");
    }
}
