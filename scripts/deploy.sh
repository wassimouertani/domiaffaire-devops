#!/usr/bin/env bash
# Déploiement de DomiAffaire sur le staging (action 16) : même commande dans le pipeline (cd.yml) et sur un poste.
#   bash scripts/deploy.sh <version>        exemple : bash scripts/deploy.sh 1.0.42
#   Retour arrière = la même commande avec la version précédente (affichée à chaque déploiement).
#
# Variables (environnement ou fichier .env, voir .env.example) : JWT_SECRET obligatoire ;
#   ACCOUNTANT_SIGNUP_CODE, CORS_ORIGIN facultatives ;
#   REGISTRE  : registre des images (défaut ghcr.io/wassimouertani) ;
#   DEPLOY_PULL=non : ne pas télécharger les images (déjà construites sur la machine, cas d'une PR) ;
#   SMOKE_DELAI : attente maximale du démarrage par le smoke test, en secondes (défaut 180).
#
# Étapes : vérifications (version, outils, variables, ports) -> téléchargement des images -> démarrage
#   -> smoke test (scripts/smoke-test.sh). Code de sortie 0 si le smoke test passe ; sinon journaux affichés et code 1.
set -uo pipefail

echec() { echo "ÉCHEC du déploiement : $*" >&2; exit 1; }

VERSION="${1:-}"
[ -n "$VERSION" ] || echec "version manquante. Usage : bash scripts/deploy.sh <version> (exemple 1.0.42)"
[[ "$VERSION" =~ ^[0-9A-Za-z][0-9A-Za-z._-]*$ ]] || echec "version invalide : « $VERSION »"
export VERSION

cd "$(dirname "$0")/.." || echec "dossier du dépôt introuvable"
COMPOSE=(docker compose -f compose.staging.yaml)

# --- 1. vérifications ---
command -v curl > /dev/null || echec "curl est introuvable"
docker info > /dev/null 2>&1 || echec "Docker ne répond pas (Docker Desktop est-il lancé ?)"
docker compose version > /dev/null 2>&1 || echec "docker compose est introuvable"

# Variables obligatoires (JWT_SECRET...) : compose refuse le fichier s'il en manque une, avec son nom.
"${COMPOSE[@]}" config -q || echec "configuration incomplète (voir le message ci-dessus et .env.example)"

# Dernière version qui a passé le smoke test sur cette machine : c'est elle qu'on redéploie pour revenir en arrière.
# Notée dans .staging-version (non versionné) à chaque déploiement réussi.
FICHIER_VERSION=.staging-version
precedente="$(cat "$FICHIER_VERSION" 2> /dev/null || true)"

# Ports : s'ils ne sont pas déjà tenus par ce staging, ils doivent être libres (curl 7 = connexion refusée).
if [ -z "$("${COMPOSE[@]}" ps -q 2> /dev/null)" ]; then
  for port in 8080 4200; do
    curl -s -o /dev/null --max-time 2 "http://localhost:$port/"
    [ $? = 7 ] || echec "le port $port est déjà utilisé (version actuelle ou v0 lancée par compose.yaml encore en marche ?)"
  done
fi

echo "Déploiement de la version $VERSION (dernière version réussie : ${precedente:-aucune})"

# --- 2. images ---
if [ "${DEPLOY_PULL:-oui}" != "non" ]; then
  "${COMPOSE[@]}" pull || echec "images de la version $VERSION introuvables dans le registre ${REGISTRE:-ghcr.io/wassimouertani}"
fi

# --- 3. démarrage (seuls les conteneurs dont l'image change sont recréés ; la base garde son volume) ---
"${COMPOSE[@]}" up -d --remove-orphans || echec "démarrage des conteneurs impossible"

# --- 4. smoke test ---
if ! bash scripts/smoke-test.sh http://localhost:8080 http://localhost:4200; then
  echo "--- état des conteneurs ---" >&2
  "${COMPOSE[@]}" ps -a >&2
  echo "--- journaux (100 dernières lignes) ---" >&2
  "${COMPOSE[@]}" logs --no-color --tail 100 api web >&2
  if [ -n "$precedente" ] && [ "$precedente" != "$VERSION" ]; then
    echo "Retour arrière : bash scripts/deploy.sh $precedente" >&2
  fi
  echec "la version $VERSION ne passe pas le smoke test"
fi

echo "$VERSION" > "$FICHIER_VERSION"
echo "Version $VERSION déployée sur le staging : client http://localhost:4200 , API http://localhost:8080"
[ -n "$precedente" ] && [ "$precedente" != "$VERSION" ] && echo "Retour arrière si besoin : bash scripts/deploy.sh $precedente"
exit 0
