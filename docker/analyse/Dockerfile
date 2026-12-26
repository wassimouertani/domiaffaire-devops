# Image du service `analyse` : tous les outils de mesure, à version fixe, dans un seul conteneur.
# Utilisée par scripts/lancer-analyses.sh, qui lance les scripts/analyse-*.sh de chaque membre.

FROM zricethezav/gitleaks:v8.30.1 AS gitleaks
FROM aquasec/trivy:0.77.0 AS trivy
FROM node:20.19.4-bookworm-slim AS node
FROM docker:26.1-cli AS docker

FROM eclipse-temurin:17-jdk-jammy
RUN apt-get update \
 && apt-get install -y --no-install-recommends git curl ca-certificates python3 python3-requests \
 && rm -rf /var/lib/apt/lists/*

COPY --from=gitleaks /usr/bin/gitleaks /usr/local/bin/gitleaks
COPY --from=trivy /usr/local/bin/trivy /usr/local/bin/trivy
COPY --from=docker /usr/local/bin/docker /usr/local/bin/docker
COPY --from=node /usr/local/bin/node /usr/local/bin/node
COPY --from=node /usr/local/lib/node_modules/npm /usr/local/lib/node_modules/npm
RUN ln -s /usr/local/lib/node_modules/npm/bin/npm-cli.js /usr/local/bin/npm \
 && ln -s /usr/local/lib/node_modules/npm/bin/npx-cli.js /usr/local/bin/npx

# Le dépôt est monté depuis l'hôte (autre propriétaire) : git doit l'accepter.
RUN git config --system --add safe.directory '*'
# Testcontainers (tests d'Ines) avec Docker Desktop récent.
RUN echo "api.version=1.44" > /root/.docker-java.properties

WORKDIR /repo
# tr -d '\r' : le lanceur peut avoir des fins de ligne Windows sur un poste Windows.
ENTRYPOINT ["bash", "-c", "bash <(tr -d '\\r' < scripts/lancer-analyses.sh) \"$@\"", "--"]
