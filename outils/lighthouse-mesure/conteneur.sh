#!/usr/bin/env bash
# Point d'entrée de l'image de mesure web (Dockerfile du même dossier).
# Mesure les pages avec les mêmes adresses que sur le poste : http://localhost:4200 (client) et
# http://localhost:8080 (API). Ces deux ports sont relayés vers les services `web` et `api` du compose, car le
# client v0 appelle http://localhost:8080/ et l'API n'accepte que l'origine http://localhost:4200.
# Sorties : /sortie/lighthouse et /sortie/axe (récupérées par `docker cp`).
set -euo pipefail
PAGES="${PAGES:?PAGES manquant}"
export CHROME_PATH="$(cat /mesure/chrome-path)"
export LH_CHROME_ARGS="--no-sandbox --disable-dev-shm-usage"   # Chrome lancé en root dans un conteneur

socat TCP-LISTEN:4200,fork,reuseaddr "TCP:${CIBLE_WEB:-web:80}" &
socat TCP-LISTEN:8080,fork,reuseaddr "TCP:${CIBLE_API:-api:8080}" &
for _ in $(seq 1 30); do curl -fsS -m 5 -o /dev/null http://localhost:4200/ && break; sleep 2; done
curl -fsS -m 5 -o /dev/null http://localhost:4200/ || { echo "Client v0 injoignable (${CIBLE_WEB:-web:80})"; exit 1; }

# Compte client de test : s'il n'est pas donné, on en crée un jetable par l'inscription de l'API
# (adresse et mot de passe aléatoires, gardés en mémoire seulement ; l'adresse est masquée dans les rapports).
if [ -z "${LH_EMAIL:-}" ] || [ -z "${LH_PASSWORD:-}" ]; then
  alea="$(od -An -N6 -tx1 /dev/urandom | tr -d ' \n')"
  export LH_EMAIL="mesure-web-${alea}@exemple.tn"
  export LH_PASSWORD="Mesure1${alea}"
  tel="2$(shuf -i 1000000-9999999 -n 1)"
  printf 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==' \
    | base64 -d > /tmp/image.png
  code=$(curl -sS -m 30 -o /tmp/inscription.txt -w '%{http_code}' http://localhost:8080/api/auth/signup \
    -F "image=@/tmp/image.png;type=image/png" \
    -F "signupRequest={\"email\":\"$LH_EMAIL\",\"pwd\":\"$LH_PASSWORD\",\"firstName\":\"Mesure\",\"lastName\":\"Web\",\"phoneNumber\":\"$tel\",\"role\":\"CLIENT\"};type=application/json")
  case "$code" in 2*) echo "Compte client de test créé (HTTP $code)";;
    *) echo "Inscription du compte de test refusée (HTTP $code)"; exit 1;; esac
fi

mkdir -p /sortie/lighthouse /sortie/axe
# shellcheck disable=SC2086
node /mesure/lh-connecte.mjs /sortie/lighthouse $PAGES
# shellcheck disable=SC2086
node /mesure/axe-pages.mjs /sortie/axe $PAGES
node -e "console.log('Chrome ' + require('/mesure/node_modules/puppeteer-core/internal/revisions.js').PUPPETEER_REVISIONS.chrome + ', Node ' + process.versions.node)" \
  > /sortie/versions-web.txt
