# API DomiAffaire (Spring Boot, Java 17). Même Dockerfile pour la version actuelle (compose.yaml), le staging
# (scripts/construire-images.sh, action 16) et v0 (code du tag v0-baseline, infra/env/v0.env).
# Le code arrive par le contexte nommé « code » (voir compose.yaml, additional_contexts).

# Image d'exécution (action 15) : eclipse-temurin:17-jre-alpine par défaut, image minimale (énoncé §4.4).
# v0 garde eclipse-temurin:17-jre-jammy (infra/env/v0.env) pour ne pas changer l'environnement mesuré.
# Un ARG déclaré avant le premier FROM peut servir dans un FROM :
#   https://docs.docker.com/reference/dockerfile/#understand-how-arg-and-from-interact
ARG IMAGE_JRE=eclipse-temurin:17-jre-alpine

# --- Étape 1 : build Maven ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY --from=code pom.xml .
RUN mvn -B -q dependency:go-offline || true
COPY --from=code src ./src
# Tests ni compilés ni lancés dans l'image : le pipeline les lance avant (jobs Tests). -DskipTests ne suffit pas :
# api/pom.xml fixe <skipTests>${skipUTs}</skipTests> dans Surefire, et cette valeur passe avant -DskipTests.
# maven.test.skip est lu par Surefire et Failsafe (paramètre « skip ») et par le compilateur des tests.
RUN mvn -B -Dmaven.test.skip=true package

# --- Étape 2 : exécution (JRE seul, utilisateur non root) ---
FROM ${IMAGE_JRE}
WORKDIR /app
COPY --from=build /src/target/api-0.0.1-SNAPSHOT.jar app.jar
# Utilisateur non root donné par son numéro : la même ligne vaut pour jammy et alpine, sans créer de compte
# (ni useradd de jammy, ni adduser de BusyBox). Le JAR appartient à root, en lecture seule pour l'application ;
# Tomcat écrit ses dossiers de travail dans /tmp, ouvert à tous. Bonne pratique « USER » de Docker :
#   https://docs.docker.com/build/building/best-practices/#user
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
