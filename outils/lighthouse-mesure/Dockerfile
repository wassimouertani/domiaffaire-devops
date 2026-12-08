# Image de mesure web (Lighthouse 13.7.0 + axe-core 4.14.1) : Node et Chrome à version fixe, sans rien installer
# sur le poste. Utilisée par scripts/analyse-firas.sh (partie 4) quand Chrome ou Node 22.19 manquent, par exemple
# dans le service `analyse` du compose.
FROM node:22.19.0-bookworm-slim

RUN apt-get update \
 && apt-get install -y --no-install-recommends socat curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*

WORKDIR /mesure
COPY package.json package-lock.json ./
# Chrome est installé à l'étape suivante, à la version de puppeteer-core : pas de second téléchargement ici.
ENV PUPPETEER_SKIP_DOWNLOAD=1
RUN npm ci --no-audit --no-fund

# unzip : @puppeteer/browsers en a besoin pour extraire Chrome.
RUN apt-get update && apt-get install -y --no-install-recommends unzip && rm -rf /var/lib/apt/lists/*

# Chrome : la version attendue par puppeteer-core 26.0.0 (fixée par package-lock.json), installée avec ses
# bibliothèques système par @puppeteer/browsers (même lockfile).
RUN CHROME_VERSION="$(node -p "require('puppeteer-core/internal/revisions.js').PUPPETEER_REVISIONS.chrome")" \
 && npx browsers install "chrome@${CHROME_VERSION}" --path /opt/chrome --install-deps \
    | tail -n 1 | cut -d' ' -f2 > /mesure/chrome-path \
 && test -x "$(cat /mesure/chrome-path)"

COPY *.mjs conteneur.sh ./
ENTRYPOINT ["bash", "/mesure/conteneur.sh"]
