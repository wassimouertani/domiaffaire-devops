#!/usr/bin/env bash
# Prépare SonarQube pour refaire les mesures, sans aucun clic : utilisé par scripts/lancer-analyses.sh quand
# SONAR_TOKEN n'est pas donné (poste vierge). Écrit le jeton sur la sortie standard, et tout le reste sur
# la sortie d'erreur :   SONAR_TOKEN="$(bash scripts/preparer-sonarqube.sh)"
#
# 1. attend SonarQube 26.10.0.133078 (service `sonarqube` du compose :
#    docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube) ;
# 2. serveur neuf (admin/admin) : change le mot de passe admin (SONAR_ADMIN_PASSWORD, sinon aléatoire et oublié) ;
# 3. crée un jeton (gardé en mémoire, jamais écrit dans un fichier) ;
# 4. restaure le profil d'équipe DomiAffaire (export de référence docs/mesures/v0/sonarqube/, Java et TS)
#    et le met par défaut ;
# 5. analyse v0-baseline si les projets n'existent pas (sauf SANS_V0=1, pour le pipeline) : domiaffaire-api-v0 (Maven) et domiaffaire-web-v0
#    (sonar-scanner), mêmes versions que scripts/analyse-rihab.sh.
#
# Serveur déjà préparé à la main : donner SONAR_TOKEN, ce script n'est pas lancé.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

SONAR_VERSION=26.10.0.133078
SONAR_MAVEN_PLUGIN="org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382"
SCANNER_IMAGE="sonarsource/sonar-scanner-cli@sha256:8bb84373f00346f9a579adb7ccb2999f8cd050ab7167fa9ae08a16069de03c84"
REF="${REF:-v0-baseline}"
MESURE_VERSION="${MESURE_VERSION:-v0}"
PROFILS="docs/mesures/v0/sonarqube"            # export de référence (Rihab)
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
log() { echo "$*" >&2; }

# 1. SonarQube démarré, bonne version
log "== Préparation de SonarQube ($SONAR_HOST_URL)"
for _ in $(seq 1 60); do
  curl -fsS -m 5 "$SONAR_HOST_URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"' && break
  sleep 5
done
v="$(curl -fsS -m 10 "$SONAR_HOST_URL/api/server/version")" || { log "SonarQube injoignable : docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube"; exit 1; }
[ "$v" = "$SONAR_VERSION" ] || { log "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }

# 2. Compte admin
ADMIN_PWD="${SONAR_ADMIN_PASSWORD:-}"
if curl -fsS -m 10 -u admin:admin "$SONAR_HOST_URL/api/authentication/validate" | grep -q '"valid":true'; then
  if [ -z "$ADMIN_PWD" ]; then
    ADMIN_PWD="Mesure-$(od -An -N12 -tx1 /dev/urandom | tr -d ' \n')"
    log "  serveur neuf : mot de passe admin aléatoire (non gardé ; donner SONAR_ADMIN_PASSWORD pour l'interface)"
  fi
  curl -fsS -m 30 -u admin:admin -X POST "$SONAR_HOST_URL/api/users/change_password" \
    --data-urlencode login=admin --data-urlencode previousPassword=admin --data-urlencode "password=$ADMIN_PWD" >/dev/null
  log "  mot de passe admin changé"
elif [ -z "$ADMIN_PWD" ]; then
  log "Serveur déjà configuré : donner SONAR_TOKEN (ou SONAR_ADMIN_PASSWORD)"; exit 1
fi
A=(-u "admin:$ADMIN_PWD")

# 3. Jeton (nom unique, en mémoire seulement)
TOKEN="$(curl -fsS -m 30 "${A[@]}" -X POST "$SONAR_HOST_URL/api/user_tokens/generate" \
  --data-urlencode "name=analyse-$(date +%Y%m%d-%H%M%S)-$$" | grep -o '"token":"[^"]*"' | cut -d'"' -f4)"
[ -n "$TOKEN" ] || { log "Création du jeton impossible"; exit 1; }
api() { curl -fsS -m 60 -u "$TOKEN:" "$@"; }

# 4. Profil d'équipe DomiAffaire, par défaut pour Java et TypeScript
for lang in java ts; do
  api -X POST "$SONAR_HOST_URL/api/qualityprofiles/restore" -F "backup=@$PROFILS/profil-$lang-DomiAffaire.xml" >/dev/null
  api -X POST "$SONAR_HOST_URL/api/qualityprofiles/set_default" \
    --data-urlencode "language=$lang" --data-urlencode qualityProfile=DomiAffaire >/dev/null
  log "  profil DomiAffaire ($lang) restauré depuis $PROFILS et mis par défaut"
done

# Pipeline CI (scripts/ci-sonarqube.sh) : SANS_V0=1, le serveur est préparé sans analyser v0-baseline.
if [ "${SANS_V0:-0}" = "1" ]; then
  log "== SonarQube prêt (sans analyse de v0-baseline)"
  echo "$TOKEN"
  exit 0
fi

# 5. Analyses de v0-baseline (seulement si le projet n'a pas encore d'analyse)
a_une_analyse() { api "$SONAR_HOST_URL/api/project_analyses/search?project=$1&ps=1" 2>/dev/null | grep -q '"date"'; }
attendre() {  # $1 = fichier report-task.txt
  local id st
  id="$(grep '^ceTaskId=' "$1" | cut -d= -f2)"
  for _ in $(seq 1 120); do
    st="$(api "$SONAR_HOST_URL/api/ce/task?id=$id" | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)"
    case "$st" in SUCCESS) log "  analyse traitée"; return 0;; FAILED|CANCELED) log "Analyse $id : $st"; exit 1;; esac
    sleep 5
  done
  log "Analyse $id non traitée après 10 minutes"; exit 1
}
TRAVAIL="$(mktemp -d)"; trap 'rm -rf "$TRAVAIL"' EXIT
API_KEY="domiaffaire-api-$MESURE_VERSION"; WEB_KEY="domiaffaire-web-$MESURE_VERSION"
if ! a_une_analyse "$API_KEY" || ! a_une_analyse "$WEB_KEY"; then
  git archive "$REF" | tar -x -C "$TRAVAIL"
fi
if a_une_analyse "$API_KEY"; then
  log "  $API_KEY déjà analysé"
else
  log "== Analyse de l'API ($API_KEY, $SONAR_MAVEN_PLUGIN)"
  ( cd "$TRAVAIL/api" && bash ./mvnw -B -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
      -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$TOKEN" -Dsonar.projectKey="$API_KEY" \
      -Dsonar.scanner.metadataFilePath="$TRAVAIL/report-task-api.txt" ) > "$TRAVAIL/analyse-api.log" 2>&1 \
    || { tail -20 "$TRAVAIL/analyse-api.log" >&2; exit 1; }
  attendre "$TRAVAIL/report-task-api.txt"
fi
if a_une_analyse "$WEB_KEY"; then
  log "  $WEB_KEY déjà analysé"
else
  log "== Analyse du client ($WEB_KEY, sonar-scanner-cli à empreinte fixe)"
  # node_modules d'abord : sans les types d'Angular, l'analyseur TypeScript ne voit pas les API dépréciées
  # (S1874, CWE-477). --legacy-peer-deps : npm ci échoue sans lui à v0 (voir docs/mesures/v0/README.md).
  ( cd "$TRAVAIL/web-client-07-06-2024" && npm ci --legacy-peer-deps --ignore-scripts --no-audit --no-fund ) \
    > "$TRAVAIL/npm-ci.log" 2>&1 || { tail -20 "$TRAVAIL/npm-ci.log" >&2; exit 1; }
  # Pas de -v : lancé depuis le service `analyse`, un chemin monté serait lu sur l'hôte. Le code entre par docker cp.
  cid="$(MSYS_NO_PATHCONV=1 docker create --user root --entrypoint sonar-scanner -w /usr/src "$SCANNER_IMAGE" \
    -Dsonar.host.url="${SONAR_HOST_URL/localhost/host.docker.internal}" -Dsonar.token="$TOKEN" \
    -Dsonar.projectKey="$WEB_KEY" -Dsonar.sources=src -Dsonar.scanner.metadataFilePath=/tmp/report-task.txt)"
  MSYS_NO_PATHCONV=1 docker cp "$TRAVAIL/web-client-07-06-2024/." "$cid:/usr/src/" >/dev/null
  if ! docker start -a "$cid" > "$TRAVAIL/analyse-web.log" 2>&1; then
    tail -20 "$TRAVAIL/analyse-web.log" >&2; docker rm -f "$cid" >/dev/null; exit 1
  fi
  MSYS_NO_PATHCONV=1 docker cp "$cid:/tmp/report-task.txt" "$TRAVAIL/report-task-web.txt" >/dev/null
  docker rm -f "$cid" >/dev/null
  attendre "$TRAVAIL/report-task-web.txt"
fi
log "== SonarQube prêt"
echo "$TOKEN"
