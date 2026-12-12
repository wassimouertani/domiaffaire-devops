package com.domiaffaire.api.integration;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MongoDBContainer;

/**
 * Base des tests d'intégration : application Spring complète sur une vraie base MongoDB 6.0 dans un conteneur
 * (même image que les tests de mesure). JWT_SECRET est donné par le pipeline (clé aléatoire).
 */
@SpringBootTest(properties = {
        "LINK=http://localhost/introspection-non-utilisee",
        "GOOGLE_CLIENT_ID=test",
        "GOOGLE_CLIENT_SECRET=test"
})
abstract class IntegrationSupport {

    static final MongoDBContainer MONGO = new MongoDBContainer("mongo:6.0");

    static {
        MONGO.start();
    }

    @DynamicPropertySource
    static void mongo(DynamicPropertyRegistry registry) {
        registry.add("spring.data.mongodb.host", MONGO::getHost);
        registry.add("spring.data.mongodb.port", () -> MONGO.getMappedPort(27017));
    }
}
