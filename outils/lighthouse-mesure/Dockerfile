# Image de mesure web (Lighthouse 13.7.0 + axe-core 4.14.1) : Node et Chrome à version fixe, sans rien installer
# sur le poste. Utilisée par scripts/analyse-firas.sh (partie 4) quand Chrome ou Node 22.19 manquent, par exemple
# dans le service `analyse` du compose.
FROM node:22.19.0-bookworm-slim

# socat : relais localhost:4200 / :8080 ; unzip : @puppeteer/browsers en a besoin pour extraire Chrome.
RUN apt-get update \
 && apt-get install -y --no-install-recommends socat curl ca-certificates unzip \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /mesure
COPY package.json package-lock.json ./
# Chrome est installé plus bas, à la version de puppeteer-core : pas de second téléchargement ici.
ENV PUPPETEER_SKIP_DOWNLOAD=1
RUN npm ci --no-audit --no-fund

# Chrome : la version attendue par puppeteer-core 26.0.0 (fixée par package-lock.json), téléchargée par
# @puppeteer/browsers (même lockfile). Deux étapes : le téléchargement reste en cache si la suivante change.
RUN CHROME_VERSION="$(node -p "require('puppeteer-core/internal/revisions.js').PUPPETEER_REVISIONS.chrome")" \
 && npx browsers install "chrome@${CHROME_VERSION}" --path /opt/chrome \
    | tail -n 1 | cut -d' ' -f2 > /mesure/chrome-path \
 && test -x "$(cat /mesure/chrome-path)"
# Bibliothèques système de ce Chrome (Chrome déjà là : rien n'est retéléchargé).
RUN CHROME_VERSION="$(node -p "require('puppeteer-core/internal/revisions.js').PUPPETEER_REVISIONS.chrome")" \
 && apt-get update \
 && npx browsers install "chrome@${CHROME_VERSION}" --path /opt/chrome --install-deps >/dev/null \
 && rm -rf /var/lib/apt/lists/* \
 && "$(cat /mesure/chrome-path)" --version

COPY *.mjs conteneur.sh ./
ENTRYPOINT ["bash", "/mesure/conteneur.sh"]
