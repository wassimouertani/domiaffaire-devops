package com.domiaffaire.api.integration;

import com.domiaffaire.api.config.ControleProprietaire;
import com.domiaffaire.api.controllers.AuthController;
import com.domiaffaire.api.controllers.ClientController;
import com.domiaffaire.api.services.DeadlineServiceImpl;
import com.domiaffaire.api.services.DomiAffaireServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.security.web.SecurityFilterChain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Test d'intégration 1 : le contexte applicatif complet démarre et joint la base MongoDB. */
class ContexteApplicationIT extends IntegrationSupport {

    @Autowired
    ApplicationContext contexte;
    @Autowired
    MongoTemplate mongo;

    @Test
    void contexteChargeAvecSecuriteServicesEtControleurs() {
        assertNotNull(contexte.getBean(SecurityFilterChain.class));
        assertNotNull(contexte.getBean(DomiAffaireServiceImpl.class));
        assertNotNull(contexte.getBean(DeadlineServiceImpl.class));
        assertNotNull(contexte.getBean(ControleProprietaire.class));
        assertNotNull(contexte.getBean(AuthController.class));
        assertNotNull(contexte.getBean(ClientController.class));
    }

    @Test
    void baseMongoJointe() {
        assertEquals(1.0, ((Number) mongo.executeCommand("{ ping: 1 }").get("ok")).doubleValue());
    }
}
