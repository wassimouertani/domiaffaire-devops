# Client web DomiAffaire (Angular 15). Même Dockerfile pour la version actuelle (compose.yaml), le staging
# (scripts/construire-images.sh, action 16) et v0 (code du tag v0-baseline, infra/env/v0.env).
# Le code arrive par le contexte nommé « code » (voir compose.yaml, additional_contexts).

# --- Étape 1 : build Angular ---
FROM node:20.19.4-alpine AS build
WORKDIR /src
COPY --from=code package.json package-lock.json ./
# --legacy-peer-deps : sans cette option, `npm ci` échoue (ERESOLVE : @tinymce/tinymce-angular 8
# demande Angular >= 16, le projet utilise Angular 15.2). Défaut de reproductibilité présent depuis v0.
RUN npm ci --legacy-peer-deps
COPY --from=code angular.json tsconfig.json tsconfig.app.json tailwind.config.js ./
COPY --from=code src ./src
# Configuration du build (action 15) : « production » par défaut, pour la version actuelle et le staging (le build
# de production passe depuis l'action 8). v0 passe « development » (infra/env/v0.env) : son build de production
# échoue sur le budget de style (4 kB). ARG placé après npm ci : changer de configuration garde le cache des paquets.
ARG NG_CONFIG=production
RUN npx ng build --configuration "${NG_CONFIG}"

# --- Étape 2 : serveur web ---
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist/web-client-v1.0.0 /usr/share/nginx/html
EXPOSE 80
