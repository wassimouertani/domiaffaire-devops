#!/usr/bin/env bash
# =============================================================================
# analyse-rihab.sh : mesures M1 (Modularité), M2 (Réutilisabilité) et famille
# orientée objet (CK) de DomiAffaire. Auteure : Rihab Gharbi.
#
# Ce script refait les mesures de docs/mesures/v0/{sonarqube,oo}/ avec les
# mêmes outils et les mêmes versions. Il ne modifie jamais le code mesuré et
# n'écrit rien dans docs/ : les sorties vont dans $SORTIE (à ne pas commiter),
# pour les comparer aux valeurs officielles de docs/mesures/v0/.
#
# Prérequis :
#   - un serveur SonarQube 26.10.0.133078 démarré, avec les profils
#     « DomiAffaire » (Java et TypeScript) en Default
#     (docs/mesures/v0/sonarqube/profil-*-DomiAffaire.xml) ;
#   - java (17 ou plus), curl, awk, et docker OU sonar-scanner dans le PATH.
#
# Variables (aucun jeton n'est écrit dans un fichier) :
#   SONAR_TOKEN       (obligatoire) jeton d'analyse
#   SONAR_READ_TOKEN  (facultatif)  jeton utilisateur pour lire les mesures
#                                   (par défaut : SONAR_TOKEN)
#   SONAR_HOST_URL    (défaut http://localhost:9000)
#   SONAR_HOST_URL_DOCKER  URL vue depuis le conteneur du scanner
#                     (défaut : SONAR_HOST_URL avec localhost → host.docker.internal)
#   MESURE_VERSION    v0 ou v1 (défaut v0) : suffixe des projets et dossier de sortie
#   CODE_DIR          code à mesurer (défaut ../v0 pour v0, . pour v1)
#   SORTIE            dossier de sortie (défaut ./analyse-sortie/rihab, hors docs/)
#   CK_JAR            jar de CK déjà construit (sinon il est construit, commit fixé)
#
# Usage, depuis la racine du dépôt :
#   SONAR_TOKEN=... SONAR_READ_TOKEN=... bash scripts/analyse-rihab.sh
# =============================================================================
set -euo pipefail

# --- Versions fixées (celles des mesures v0) ---------------------------------
SONAR_MAVEN_PLUGIN="org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382"
SCANNER_IMAGE="sonarsource/sonar-scanner-cli@sha256:8bb84373f00346f9a579adb7ccb2999f8cd050ab7167fa9ae08a16069de03c84"
CK_REPO="https://github.com/mauricioaniche/ck.git"
CK_COMMIT="8a1ef91"
MAVEN_IMAGE="maven:3.9-eclipse-temurin-17"

# --- Paramètres --------------------------------------------------------------
: "${SONAR_TOKEN:?SONAR_TOKEN manquant : jeton analyse SonarQube}"
SONAR_READ_TOKEN="${SONAR_READ_TOKEN:-$SONAR_TOKEN}"
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SONAR_HOST_URL_DOCKER="${SONAR_HOST_URL_DOCKER:-${SONAR_HOST_URL/localhost/host.docker.internal}}"
MESURE_VERSION="${MESURE_VERSION:-v0}"
if [ "$MESURE_VERSION" = "v0" ]; then CODE_DIR="${CODE_DIR:-../v0}"; else CODE_DIR="${CODE_DIR:-.}"; fi
SORTIE="${SORTIE:-$PWD/analyse-sortie/rihab}"
SONAR_VERSION_ATTENDUE="26.10.0.133078"
API_KEY="domiaffaire-api-$MESURE_VERSION"
WEB_KEY="domiaffaire-web-$MESURE_VERSION"

CODE_DIR="$(cd "$CODE_DIR" && pwd)"
SQ="$SORTIE/sonarqube"
OO="$SORTIE/oo"
mkdir -p "$SQ" "$OO"
LOG="$SQ/analyse-rihab-$MESURE_VERSION.log"
: > "$LOG"

log() { echo "[$(date '+%Y-%m-%d %H:%M:%S')] $*" | tee -a "$LOG"; }
# Chemin utilisable par docker sous Windows (Git Bash / MSYS2), inchangé ailleurs
dpath() { if command -v cygpath >/dev/null 2>&1; then cygpath -w "$1"; else echo "$1"; fi; }
api() { curl -sf -u "$SONAR_READ_TOKEN:" "$SONAR_HOST_URL/api/$1"; }

log "Mesures $MESURE_VERSION : code = $CODE_DIR, sortie = $SORTIE"
[ -f "$CODE_DIR/api/mvnw" ] || { log "ERREUR : $CODE_DIR/api/mvnw introuvable"; exit 1; }

# --- 0. Vérifications SonarQube ----------------------------------------------
SQ_VERSION="$(curl -sf "$SONAR_HOST_URL/api/server/version")" || { log "ERREUR : SonarQube injoignable sur $SONAR_HOST_URL"; exit 1; }
log "SonarQube $SQ_VERSION"
[ "$SQ_VERSION" = "$SONAR_VERSION_ATTENDUE" ] || { log "ERREUR : SonarQube $SONAR_VERSION_ATTENDUE attendu, trouvé $SQ_VERSION"; exit 1; }
for lang in java ts; do
  default_profile="$(api "qualityprofiles/search?language=$lang&defaults=true" | grep -o '"name":"[^"]*"' | head -1 | cut -d'"' -f4)"
  log "Profil par défaut $lang : $default_profile"
  [ "$default_profile" = "DomiAffaire" ] || { log "ERREUR : le profil $lang par défaut doit être DomiAffaire"; exit 1; }
done

# Attend la fin du traitement d'une analyse par SonarQube (Compute Engine)
attendre_analyse() {
  local task_file="$1" task_id status
  [ -f "$task_file" ] || { log "ERREUR : fichier $task_file absent (analyse non envoyée ?)"; exit 1; }
  task_id="$(grep '^ceTaskId=' "$task_file" | cut -d= -f2)"
  for _ in $(seq 1 60); do
    status="$(api "ce/task?id=$task_id" | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)"
    case "$status" in
      SUCCESS) log "Analyse $task_id traitée"; return 0 ;;
      FAILED|CANCELED) log "ERREUR : analyse $task_id $status"; exit 1 ;;
    esac
    sleep 5
  done
  log "ERREUR : analyse $task_id non traitée après 5 minutes"; exit 1
}

# --- 1. Analyse de l'API (Maven) ---------------------------------------------
log "Analyse de l'API ($API_KEY), plugin $SONAR_MAVEN_PLUGIN"
( cd "$CODE_DIR/api" && ./mvnw -B -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
    -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" -Dsonar.projectKey="$API_KEY" \
    -Dsonar.scanner.metadataFilePath="$(dpath "$SQ/report-task-api.txt")" ) >> "$LOG" 2>&1
grep -E "Quality profile for java|ANALYSIS SUCCESSFUL" "$LOG" | tail -2 || true
attendre_analyse "$SQ/report-task-api.txt"

# --- 2. Analyse du client (SonarScanner CLI) ---------------------------------
log "Analyse du client ($WEB_KEY)"
WEB_DIR="$CODE_DIR/web-client-07-06-2024"
if command -v docker >/dev/null 2>&1; then
  log "Scanner : $SCANNER_IMAGE"
  MSYS_NO_PATHCONV=1 docker run --rm -v "$(dpath "$WEB_DIR"):/usr/src" -v "$(dpath "$SQ"):/sortie" "$SCANNER_IMAGE" \
    -Dsonar.host.url="$SONAR_HOST_URL_DOCKER" -Dsonar.token="$SONAR_TOKEN" \
    -Dsonar.projectKey="$WEB_KEY" -Dsonar.sources=src \
    -Dsonar.scanner.metadataFilePath=/sortie/report-task-web.txt >> "$LOG" 2>&1
else
  log "Scanner : sonar-scanner du PATH ($(sonar-scanner --version 2>/dev/null | grep -o 'SonarScanner CLI [0-9.]*' | head -1))"
  ( cd "$WEB_DIR" && sonar-scanner -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" \
      -Dsonar.projectKey="$WEB_KEY" -Dsonar.sources=src \
      -Dsonar.scanner.metadataFilePath="$SQ/report-task-web.txt" ) >> "$LOG" 2>&1
fi
grep -E "SonarScanner CLI|Quality profile for ts|ANALYSIS SUCCESSFUL" "$LOG" | tail -3 || true
attendre_analyse "$SQ/report-task-web.txt"

# --- 3. M1 : S1200 et S104 ---------------------------------------------------
log "M1 : exports S1200 / S104"
api "issues/search?componentKeys=$API_KEY&rules=java:S1200&resolved=false&ps=500" > "$SQ/m1-S1200-api-$MESURE_VERSION.json"
api "issues/search?componentKeys=$API_KEY&rules=java:S104&resolved=false&ps=500"  > "$SQ/m1-S104-api-$MESURE_VERSION.json"
api "issues/search?componentKeys=$WEB_KEY&rules=typescript:S104&resolved=false&ps=500" > "$SQ/m1-S104-web-$MESURE_VERSION.json"
api "measures/component_tree?component=$API_KEY&qualifiers=FIL&q=DomiAffaireServiceImpl&metricKeys=lines,ncloc,complexity" \
  > "$SQ/m1-DomiAffaireServiceImpl-api-$MESURE_VERSION.json"

# --- 4. M2 : duplications ----------------------------------------------------
log "M2 : exports des duplications"
for p in api web; do
  key="domiaffaire-$p-$MESURE_VERSION"
  api "measures/component?component=$key&metricKeys=duplicated_lines_density,duplicated_lines,duplicated_blocks,duplicated_files,lines" \
    > "$SQ/m2-duplications-$p-$MESURE_VERSION.json"
  api "measures/component_tree?component=$key&qualifiers=FIL&metricKeys=duplicated_lines,duplicated_lines_density,duplicated_blocks&s=metric&metricSort=duplicated_lines&asc=false&metricSortFilter=withMeasuresOnly&ps=500" \
    > "$SQ/m2-duplications-fichiers-$p-$MESURE_VERSION.json"
done
for c in AccountantController ClientController AdminController UserController; do
  if api "duplications/show?key=$API_KEY:src/main/java/com/domiaffaire/api/controllers/$c.java" > "$SQ/m2-blocs-$c-api-$MESURE_VERSION.json"; then :; else
    log "Remarque : $c.java absent ou sans duplication"; rm -f "$SQ/m2-blocs-$c-api-$MESURE_VERSION.json"; fi
done

# --- 5. CK -------------------------------------------------------------------
if [ -z "${CK_JAR:-}" ]; then
  CK_SRC="${CK_SRC:-$HOME/outils/ck}"
  if [ ! -d "$CK_SRC/.git" ]; then git clone -q "$CK_REPO" "$CK_SRC"; fi
  git -C "$CK_SRC" checkout -q "$CK_COMMIT"
  CK_JAR="$(ls "$CK_SRC"/target/ck-*-jar-with-dependencies.jar 2>/dev/null | head -1 || true)"
  if [ -z "$CK_JAR" ]; then
    log "Construction de CK (commit $CK_COMMIT) avec $MAVEN_IMAGE"
    MSYS_NO_PATHCONV=1 docker run --rm -v "$(dpath "$CK_SRC"):/ck" -w /ck "$MAVEN_IMAGE" \
      mvn -B -q -DskipTests clean package >> "$LOG" 2>&1
    CK_JAR="$(ls "$CK_SRC"/target/ck-*-jar-with-dependencies.jar | head -1)"
  fi
fi
log "CK : $CK_JAR (commit $CK_COMMIT), $(java -version 2>&1 | head -1)"
java -jar "$CK_JAR" "$CODE_DIR/api/src/main/java" false 0 false "$OO/" >> "$LOG" 2>&1

# Statistiques de class.csv (moyenne, max, classe du max ; DIT > 7)
awk -F',' '
  NR==1 { for (i=1;i<=NF;i++) col[$i]=i; next }
  {
    n++; split($2, parts, "."); name=parts[length(parts)]
    split("cbo lcom dit noc wmc rfc loc", m, " ")
    for (k in m) { v=$(col[m[k]])+0; sum[m[k]]+=v; if (v>max[m[k]] || n==1) { max[m[k]]=v; who[m[k]]=name } }
    if ($(col["dit"])+0 > 7) dit7++
  }
  END {
    printf "Classes (class.csv) : %d\n", n
    split("cbo lcom dit noc wmc rfc loc", m, " ")
    for (k=1;k<=7;k++) printf "%-5s moyenne %.2f  max %d (%s)\n", toupper(m[k]), sum[m[k]]/n, max[m[k]], who[m[k]]
    printf "Classes avec DIT > 7 (M1) : %d\n", dit7+0
  }' "$OO/class.csv" | tee "$OO/ck-stats-$MESURE_VERSION.txt" | tee -a "$LOG"

# --- 6. Résumé M1 / M2 -------------------------------------------------------
total() { grep -o '"total":[0-9]*' "$1" | head -1 | cut -d: -f2; }
valeur() { grep -o "\"metric\":\"$2\",\"value\":\"[^\"]*\"" "$1" | cut -d'"' -f8; }
{
  echo "=== Résumé $MESURE_VERSION (SonarQube $SQ_VERSION) ==="
  echo "M1 S1200 (classes > 20 dépendances, API) : $(total "$SQ/m1-S1200-api-$MESURE_VERSION.json")"
  echo "M1 S104 (fichiers Java > 750 lignes)     : $(total "$SQ/m1-S104-api-$MESURE_VERSION.json")"
  echo "M1 S104 (fichiers TS > 1000 lignes)      : $(total "$SQ/m1-S104-web-$MESURE_VERSION.json")"
  echo "M1 DIT > 7 (CK)                          : $(grep -o 'DIT > 7 (M1) : [0-9]*' "$OO/ck-stats-$MESURE_VERSION.txt" | grep -o '[0-9]*$')"
  echo "M2 duplications API (%)                  : $(valeur "$SQ/m2-duplications-api-$MESURE_VERSION.json" duplicated_lines_density)"
  echo "M2 duplications client (%)               : $(valeur "$SQ/m2-duplications-web-$MESURE_VERSION.json" duplicated_lines_density)"
} | tee "$SQ/resume-rihab-$MESURE_VERSION.txt" | tee -a "$LOG"

log "Terminé. Sorties dans $SORTIE (à comparer avec docs/mesures/v0/sonarqube et docs/mesures/v0/oo ; ne pas commiter)"
