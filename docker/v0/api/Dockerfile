# API DomiAffaire v0 (Spring Boot 3.1, Java 17) — image de mesure, code du tag v0-baseline non modifié.
# Le code arrive par le contexte nommé « code » (voir compose.yaml, additional_contexts).
# Même Dockerfile pour l'image de staging (action 16), avec le code courant : scripts/construire-images.sh.

# --- Étape 1 : build Maven ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY --from=code pom.xml .
RUN mvn -B -q dependency:go-offline || true
COPY --from=code src ./src
# v0 n'a aucun test : -DskipTests ne retire rien.
RUN mvn -B -DskipTests package

# --- Étape 2 : exécution (JRE seul, utilisateur non root) ---
FROM eclipse-temurin:17-jre-jammy
RUN useradd --system --create-home app
WORKDIR /app
COPY --from=build /src/target/api-0.0.1-SNAPSHOT.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
