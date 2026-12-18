# Client web DomiAffaire v0 (Angular 15) — image de mesure, code du tag v0-baseline non modifié.
# Le code arrive par le contexte nommé « code » (voir compose.yaml, additional_contexts).
# Même Dockerfile pour l'image de staging (action 16), avec le code courant : scripts/construire-images.sh.

# --- Étape 1 : build Angular ---
FROM node:20.19.4-alpine AS build
WORKDIR /src
COPY --from=code package.json package-lock.json ./
# --legacy-peer-deps : sans cette option, `npm ci` échoue à v0 (ERESOLVE : @tinymce/tinymce-angular 8
# demande Angular >= 16, le projet utilise Angular 15.2). Défaut de reproductibilité v0, corrigé en Improve.
RUN npm ci --legacy-peer-deps
COPY --from=code angular.json tsconfig.json tsconfig.app.json tailwind.config.js ./
COPY --from=code src ./src
# Configuration « development » : le build de production de v0 échoue sur le budget de style (4 kB).
RUN npx ng build --configuration development

# --- Étape 2 : serveur web ---
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist/web-client-v1.0.0 /usr/share/nginx/html
EXPOSE 80
