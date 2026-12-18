#!/usr/bin/env bash
# Smoke test de l'application déployée (action 29) : l'application répond-elle, de bout en bout ?
#   bash scripts/smoke-test.sh [url_api] [url_client]
#   défauts : http://localhost:8080  http://localhost:4200
#   SMOKE_DELAI : temps maximal d'attente du démarrage, en secondes (défaut 180).
#
# 1. attend que /actuator/health réponde (l'API démarre en quelques dizaines de secondes) ;
# 2. vérifie : santé UP (MongoDB comprise), route publique 200, route protégée sans jeton 403, page du client.
# Code de sortie : 0 si tout passe, 1 au premier échec (le pipeline de déploiement s'arrête alors).
set -uo pipefail

API="${1:-http://localhost:8080}"
WEB="${2:-http://localhost:4200}"
DELAI="${SMOKE_DELAI:-180}"
API="${API%/}"
WEB="${WEB%/}"

echec() { echo "ÉCHEC : $*" >&2; exit 1; }
ok() { echo "ok     : $*"; }

# requete <url> [secondes] : remplit CODE (code HTTP, 000 sans réponse), CORPS et ERREUR (code de sortie de curl).
# 10 s par défaut : une route bloquée compte comme en panne.
requete() {
  local corps
  corps="$(curl -s --max-time "${2:-10}" -w $'\n%{http_code}' "$1" 2>/dev/null)"
  ERREUR=$?
  [ "$ERREUR" = 0 ] || corps=$'\n000'
  CODE="${corps##*$'\n'}"
  CORPS="${corps%$'\n'*}"
}

command -v curl > /dev/null || echec "curl est introuvable"

# --- 1. attente du démarrage : tant que l'API n'est pas encore lancée ---
# curl 7 : connexion refusée (API lancée à la main) ; curl 52 et 56 : connexion acceptée puis fermée sans réponse
# (API dans un conteneur : Docker tient le port publié avant que l'application écoute).
echo "Smoke test : API $API , client $WEB (attente maximale ${DELAI} s)"
debut=$SECONDS
requete "$API/actuator/health" 2
while [ "$ERREUR" = 7 ] || [ "$ERREUR" = 52 ] || [ "$ERREUR" = 56 ]; do
  [ $((SECONDS - debut)) -ge "$DELAI" ] && echec "l'API n'écoute pas après ${DELAI} s ($API)"
  sleep 3
  requete "$API/actuator/health" 2
done
ok "API joignable après $((SECONDS - debut)) s"

# --- 2. contrôles ---
# 40 s pour la santé : si MongoDB est arrêtée, le pilote attend 30 s avant que la santé réponde DOWN (HTTP 503).
requete "$API/actuator/health" 40
[ "$CODE" = 200 ] && [[ "$CORPS" == *'"status":"UP"'* ]] \
  || echec "santé de l'API : HTTP $CODE, réponse $CORPS (attendu 200 et UP ; DOWN = MongoDB ou un composant en panne)"
ok "santé UP (HTTP 200)"

requete "$API/api/visitors/packs"
[ "$CODE" = 200 ] || echec "route publique /api/visitors/packs : HTTP $CODE (attendu 200)"
ok "route publique /api/visitors/packs (HTTP 200)"

requete "$API/api/clients/sonde@smoke.local"
[ "$CODE" = 403 ] || echec "route protégée sans jeton /api/clients/{email} : HTTP $CODE (attendu 403)"
ok "route protégée refusée sans jeton (HTTP 403)"

requete "$WEB/"
[ "$CODE" = 200 ] && [[ "$CORPS" == *'<app-root'* ]] \
  || echec "page du client $WEB/ : HTTP $CODE (attendu 200 avec <app-root>)"
ok "page du client servie (HTTP 200)"

echo "Smoke test réussi : 4 contrôles sur 4."
