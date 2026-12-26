#!/usr/bin/env bash
# Re-mesure v1 de Firas (phase Control, §5.2) : M3 Analysabilité, M4 Modifiabilité, build de production, puis
# famille web (Lighthouse, axe), avec les mêmes outils, les mêmes versions et les mêmes réglages que v0
# (docs/mesures/v0/web, scripts/analyse-firas.sh), puis tableau v0 -> v1 -> seuil du contrat.
#
#   bash scripts/mesure-v1-firas.sh                                  # mesure officielle : tag v1-final
#   MESURE_V1_AVANT_TAG=1 REF=fa60327 bash scripts/mesure-v1-firas.sh   # partie de Firas avant le tag
#   REF=HEAD bash scripts/mesure-v1-firas.sh                         # essai sur un autre commit (NON officiel)
#
# Parties (variable PARTIES, défaut « sonar eslint build ») ; le tableau est refait à la fin de chaque lancement,
# à partir de tous les fichiers présents dans $SORTIE :
#   sonar   M3 (S106, S4507, S3776, S1541) et M4 (ratio de dette) : analyse de REF par SonarQube, puis mêmes
#           requêtes que v0. Il faut Java 17, Docker (scanner du client), Node, et SonarQube 26.10.0.133078 :
#           serveur neuf (préparé ici par scripts/preparer-sonarqube.sh, sans analyser v0) ou SONAR_TOKEN.
#   eslint  M3 no-console et M4 no-explicit-any (outils/eslint-mesure), `grep any` du contrat, et `any` sur les
#           lignes ajoutées ou modifiées depuis v0-baseline (seuil du contrat : code nouveau ou modifié).
#   build   build de production Angular (npx ng build --configuration production).
#   web     Lighthouse + axe sur les 5 pages de v0, sur le poste : version de REF déjà lancée sur :8080 et :4200
#           depuis CE dossier (le script vérifie que son code est celui de REF), CHROME_PATH, LH_EMAIL,
#           LH_PASSWORD, Node >= 22.19. Partie séparée : PARTIES=web.
#   (PARTIES=aucune : refaire seulement le tableau.)
#
# Lancé aussi par le workflow .github/workflows/mesure-v1-firas.yml (parties sonar, eslint, build).
#
# Mêmes réglages que v0 : même profil DomiAffaire, même plugin Maven et même image du scanner (versions lues dans
# scripts/preparer-sonarqube.sh, comme scripts/mesure-v1-ines.sh), code pris par git archive (pas de .git), client
# analysé avec node_modules et -Dsonar.sources=src ; ESLint 8.57.1 et typescript-eslint 5.62.0 avec le même
# .eslintrc.json et les mêmes options (sans --no-inline-config, comme v0 : les commentaires eslint-disable sont
# comptés à part) ; même commande grep ; Node 18.20.8 pour ESLint et le build ; mêmes pages, mêmes scripts et mêmes
# réglages Lighthouse / axe (outils/lighthouse-mesure, versions du package-lock.json).
# Différences avec v0 (aucune ne change un comptage) :
#   - les lectures SonarQube ne comptent pas les issues fermées (status CLOSED) : sur un serveur neuf il n'y en a
#     pas, comme à v0 ; sur un serveur où le projet a déjà été analysé, une issue corrigée reste listée « CLOSED » ;
#   - NG_CLI_ANALYTICS=false pour le build : supprime seulement la question d'Angular sur les statistiques d'usage
#     (à v0, ng serve avait écrit sa réponse dans angular.json) ;
#   - « any sur le code nouveau ou modifié » : v0 n'avait pas de nouveau code, cette ligne n'a pas de valeur v0.
#
# Variables (facultatives) :
#   REF             commit ou tag mesuré, défaut v1-final
#   VERSION         nom de la mesure, défaut v1 (projets SonarQube domiaffaire-api-<VERSION>, domiaffaire-web-<VERSION>)
#   PARTIES         défaut « sonar eslint build » ; « web » pour Lighthouse + axe ; « aucune » pour le tableau seul
#   SONAR_HOST_URL  défaut http://localhost:9000      SONAR_TOKEN  jeton (sinon serveur neuf préparé ici)
#   CHROME_PATH, LH_EMAIL, LH_PASSWORD, LH_BASE_URL (défaut http://localhost:4200), LH_API_URL (défaut
#                   http://localhost:8080/) : partie web, comme scripts/analyse-firas.sh
#   NODE_AUTRE=1    accepte un autre Node que 18.20.8 pour ESLint et le build (écrit dans versions-*.txt)
#   SORTIE          défaut ./analyse-sortie/firas-<VERSION> (hors docs/, à ne pas commiter)
#   MESURE_V1_AVANT_TAG=1  mesure v1 de la partie de Firas sur REF avant le tag v1-final (même règle que la partie
#                   d'Ines : la partie d'un membre est mesurée dès que ses actions sont fusionnées)
#   COPIER=1        copie les résultats dans docs/mesures/<VERSION>/web/ (seulement pour v1-final ou
#                   MESURE_V1_AVANT_TAG=1), à relire puis commiter dans une PR

set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

REF="${REF:-v1-final}"
VERSION="${VERSION:-v1}"
PARTIES="${PARTIES:-sonar eslint build}"
eval "$(grep -E '^(SONAR_VERSION|SONAR_MAVEN_PLUGIN|SCANNER_IMAGE)=' scripts/preparer-sonarqube.sh)"
NODE_V0=18.20.8          # Node de v0 pour ESLint et le build (docs/mesures/v0/web/m3-m4-v0.md, web-v0.md)
NODE_WEB_MIN=22.19       # Lighthouse 13.7.0 demande Node >= 22.19 (v0 : Node 22.22.0)
PAGES="accueil:/ inscription:/register domiciliation:/client/domiciliation-request blog:/client/all-blogs espace-client:/client/profile"
CLIENT_DIR=web-client-07-06-2024
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
export LH_BASE_URL="${LH_BASE_URL:-http://localhost:4200}"
export LH_API_URL="${LH_API_URL:-http://localhost:8080/}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/firas-$VERSION}"
V0="$PWD/docs/mesures/v0/web"
API_KEY="domiaffaire-api-$VERSION"
WEB_KEY="domiaffaire-web-$VERSION"
export SONAR_HOST_URL PYTHONIOENCODING=utf-8
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx512m}"

PY=""
for c in python3 python; do
  if "$c" -c 'import sys; sys.exit(sys.version_info < (3, 8))' 2>/dev/null; then PY=$c; break; fi
done
[ -n "$PY" ] || { echo "Python 3.8 ou plus attendu"; exit 1; }
command -v node >/dev/null || { echo "Node attendu dans le PATH"; exit 1; }

COMMIT="$(git rev-parse -q --verify "$REF^{commit}")" \
  || { echo "$REF introuvable (tag v1-final pas encore posé ? git fetch --tags)"; exit 1; }
git cat-file -e "v0-baseline^{commit}" || { echo "Tag v0-baseline absent : git fetch --tags"; exit 1; }
OFFICIEL=non; [ "$REF" = v1-final ] && OFFICIEL=oui
[ "${MESURE_V1_AVANT_TAG:-0}" = "1" ] && OFFICIEL=avant-tag

TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL" 2>/dev/null || true' EXIT
mkdir -p "$SORTIE"
# Sous Git Bash (Windows), Node ne comprend pas les chemins « /c/... » : on passe en « C:/... » (comme analyse-firas.sh).
if command -v cygpath >/dev/null 2>&1; then
  SORTIE="$(cygpath -m "$SORTIE")"; V0="$(cygpath -m "$V0")"; TRAVAIL="$(cygpath -m "$TRAVAIL")"
fi

a_faire() { case " $PARTIES " in *" $1 "*) return 0;; *) return 1;; esac; }
entete() {  # $1 = partie : début de versions-<partie>.txt (relu par le tableau pour vérifier le commit)
  { echo "partie: $1"; echo "commit: $COMMIT"; echo "ref: $REF"; echo "officielle: $OFFICIEL"
    echo "date: $(date -u +%FT%TZ)"; echo "Node $(node --version), npm $(npm --version)"; } > "$SORTIE/versions-$1.txt"
}
node_v0() {  # ESLint et build : même Node que v0, sauf NODE_AUTRE=1 (écrit)
  local n; n="$(node --version | tr -d 'v\r')"
  if [ "$n" != "$NODE_V0" ]; then
    [ "${NODE_AUTRE:-0}" = "1" ] || { echo "Node $NODE_V0 attendu (même version que v0), trouvé $n (NODE_AUTRE=1 pour passer outre)"; exit 1; }
    echo "DIFFÉRENCE AVEC v0 : Node $n au lieu de $NODE_V0 (NODE_AUTRE=1)" | tee -a "$SORTIE/versions-$1.txt"
  fi
}
echo "== Mesure $VERSION de Firas : $REF = $COMMIT (officielle : $OFFICIEL), parties : $PARTIES"

# --- sonar : M3 / M4 ----------------------------------------------------------
if a_faire sonar; then
  echo "== SonarQube $SONAR_VERSION ($SONAR_HOST_URL) : M3, M4"
  rm -rf "$SORTIE/sonarqube"; mkdir -p "$SORTIE/sonarqube" "$TRAVAIL/sonar"
  entete sonar
  java -version 2>&1 | head -1 | tee -a "$SORTIE/versions-sonar.txt"
  grep -q '"17\.' <(java -version 2>&1) || { echo "Java 17 attendu (comme v0)"; exit 1; }
  # Le service SonarQube du workflow démarre en même temps que le job : attendre « UP » (5 min au plus), comme
  # scripts/preparer-sonarqube.sh. Sans cette attente, le premier run s'arrêtait sur « Connection reset by peer ».
  for _ in $(seq 1 60); do
    curl -fsS -m 5 "$SONAR_HOST_URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"' && break
    sleep 5
  done
  v="$(curl -fsS -m 10 "$SONAR_HOST_URL/api/server/version")" || { echo "SonarQube injoignable"; exit 1; }
  [ "$v" = "$SONAR_VERSION" ] || { echo "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }
  echo "SonarQube $v" >> "$SORTIE/versions-sonar.txt"
  if [ -z "${SONAR_TOKEN:-}" ]; then
    SONAR_TOKEN="$(SANS_V0=1 bash <(tr -d '\r' < scripts/preparer-sonarqube.sh))"
  fi
  export SONAR_TOKEN
  [ -n "${GITHUB_ACTIONS:-}" ] && echo "::add-mask::$SONAR_TOKEN"
  sonar() { curl -fsS -m 60 -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/$1"; }
  attendre() {  # $1 = fichier report-task.txt (même attente que scripts/mesure-v1-ines.sh)
    local id st
    id="$(grep '^ceTaskId=' "$1" | cut -d= -f2)"
    for _ in $(seq 1 120); do
      st="$(sonar "ce/task?id=$id" | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)"
      case "$st" in SUCCESS) echo "  analyse traitée"; return 0;; FAILED|CANCELED) echo "Analyse $id : $st"; exit 1;; esac
      sleep 5
    done
    echo "Analyse $id non traitée après 10 minutes"; exit 1
  }
  git archive "$COMMIT" | tar -x -C "$TRAVAIL/sonar"

  echo "== Analyse de l'API ($API_KEY), mêmes options que v0"
  ( cd "$TRAVAIL/sonar/api" && bash ./mvnw -B -ntp -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
      -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" -Dsonar.projectKey="$API_KEY" \
      -Dsonar.projectVersion="$VERSION" -Dsonar.scanner.metadataFilePath="$TRAVAIL/report-task-api.txt" ) \
    > "$SORTIE/sonarqube/sonar-analyse-api.log" 2>&1 || { tail -30 "$SORTIE/sonarqube/sonar-analyse-api.log"; exit 1; }
  attendre "$TRAVAIL/report-task-api.txt"

  echo "== Analyse du client ($WEB_KEY), mêmes options que v0"
  ( cd "$TRAVAIL/sonar/$CLIENT_DIR" && npm ci --legacy-peer-deps --ignore-scripts --no-audit --no-fund ) \
    > "$SORTIE/sonarqube/npm-ci.log" 2>&1 || { tail -30 "$SORTIE/sonarqube/npm-ci.log"; exit 1; }
  # Code copié dans le conteneur (pas de -v) ; host-gateway : le conteneur joint SonarQube sur l'hôte (Linux et Windows).
  cid="$(MSYS_NO_PATHCONV=1 docker create --user root --add-host=host.docker.internal:host-gateway \
    --entrypoint sonar-scanner -w /usr/src "$SCANNER_IMAGE" \
    -Dsonar.host.url="${SONAR_HOST_URL/localhost/host.docker.internal}" -Dsonar.token="$SONAR_TOKEN" \
    -Dsonar.projectKey="$WEB_KEY" -Dsonar.projectVersion="$VERSION" -Dsonar.sources=src \
    -Dsonar.scanner.metadataFilePath=/tmp/report-task.txt)"
  MSYS_NO_PATHCONV=1 docker cp "$TRAVAIL/sonar/$CLIENT_DIR/." "$cid:/usr/src/" >/dev/null
  if ! docker start -a "$cid" > "$SORTIE/sonarqube/sonar-analyse-web.log" 2>&1; then
    tail -30 "$SORTIE/sonarqube/sonar-analyse-web.log"; docker rm -f "$cid" >/dev/null; exit 1
  fi
  MSYS_NO_PATHCONV=1 docker cp "$cid:/tmp/report-task.txt" "$TRAVAIL/report-task-web.txt" >/dev/null
  docker rm -f "$cid" >/dev/null
  attendre "$TRAVAIL/report-task-web.txt"
  grep -h -E "Quality profile for (java|ts)" "$SORTIE/sonarqube/"sonar-analyse-*.log | tee -a "$SORTIE/versions-sonar.txt" || true

  echo "== Lectures M3 / M4 (mêmes requêtes que v0, mêmes noms de fichiers)"
  sonar "issues/search?componentKeys=$API_KEY&rules=java:S106,java:S4507&ps=500" > "$SORTIE/sonarqube/m3-api-s106-s4507.json"
  for p in api web; do
    lang=java; [ "$p" = web ] && lang=typescript
    k="domiaffaire-$p-$VERSION"
    for r in S3776 S1541; do
      sonar "issues/search?componentKeys=$k&rules=$lang:$r&ps=500" > "$SORTIE/sonarqube/m3-$p-$(echo "$r" | tr 'S' 's').json"
    done
    sonar "measures/component?component=$k&metricKeys=sqale_debt_ratio,sqale_index,sqale_rating,ncloc" > "$SORTIE/sonarqube/m4-$p.json"
  done
fi

# --- eslint : M3 no-console, M4 any ----------------------------------------------
if a_faire eslint; then
  echo "== ESLint (no-console, no-explicit-any), grep any, any du code nouveau ou modifié"
  rm -rf "$SORTIE/eslint"; mkdir -p "$SORTIE/eslint" "$TRAVAIL/code" "$TRAVAIL/eslint"
  entete eslint
  node_v0 eslint
  git archive "$COMMIT" "$CLIENT_DIR/src" | tar -x -C "$TRAVAIL/code"
  CLIENT="$TRAVAIL/code/$CLIENT_DIR"
  cp outils/eslint-mesure/package.json outils/eslint-mesure/package-lock.json outils/eslint-mesure/.eslintrc.json "$TRAVAIL/eslint/"
  ( cd "$TRAVAIL/eslint" && npm ci --silent --no-audit --no-fund )
  E="$TRAVAIL/eslint/node_modules/.bin/eslint"
  echo "ESLint $("$E" --version)" | tee -a "$SORTIE/versions-eslint.txt"
  # Mêmes options que v0 (scripts/analyse-firas.sh). Code 1 = problèmes trouvés : c'est la mesure.
  "$E" --no-eslintrc -c "$TRAVAIL/eslint/.eslintrc.json" --resolve-plugins-relative-to "$TRAVAIL/eslint" \
    -f json "$CLIENT/src/**/*.ts" > "$SORTIE/eslint/eslint-$VERSION.json" || true
  node -e "JSON.parse(require('fs').readFileSync(process.argv[1],'utf8'))" "$SORTIE/eslint/eslint-$VERSION.json" \
    || { echo "ESLint n'a pas écrit de rapport JSON valide"; exit 1; }
  # Appel exact (console.log, console.error...) de chaque no-console, lu dans le code mesuré : détail du total.
  node - "$SORTIE/eslint/eslint-$VERSION.json" "$CLIENT_DIR/" > "$SORTIE/eslint/console-$VERSION.txt" <<'EOF'
const fs = require('fs');
const [rapport, dossier] = process.argv.slice(2);
for (const f of JSON.parse(fs.readFileSync(rapport, 'utf8'))) {
  const msgs = f.messages.filter((m) => m.ruleId === 'no-console');
  if (!msgs.length) continue;
  const lignes = fs.readFileSync(f.filePath, 'utf8').split(/\r?\n/);
  const rel = f.filePath.replace(/\\/g, '/').split(dossier).pop();
  for (const m of msgs) {
    const appel = (lignes[m.line - 1].slice(m.column - 1).match(/^console\s*\.\s*(\w+)/) || [, '?'])[1];
    console.log(`${dossier}${rel}:${m.line} console.${appel}`);
  }
}
EOF
  # Commande du contrat (docs/contrat-qualite.md, M4)
  ( cd "$CLIENT" && grep -rEo ':\s*any\b|<any>|as any|any\[\]' --include=*.ts src | wc -l | tr -d ' ' ) > "$SORTIE/eslint/grep-any-$VERSION.txt"
  # Information : ESLint est lancé comme à v0, sans --no-inline-config ; on compte les commentaires qui désactivent une règle.
  ( cd "$CLIENT" && { grep -rEn 'eslint-disable' --include=*.ts src || true; } ) > "$SORTIE/eslint/eslint-disable-$VERSION.txt"
  # Lignes ajoutées ou modifiées depuis v0-baseline (mêmes options que scripts/eslint_nouveau_code.py) :
  # le seuil « 0 any » du contrat porte sur ce code-là.
  git -c core.quotepath=false diff --no-color --no-ext-diff -U0 -M --diff-filter=AMR v0-baseline "$COMMIT" \
    -- "$CLIENT_DIR/src" > "$SORTIE/eslint/diff-client-v0-$VERSION.txt"
  echo "  grep any : $(cat "$SORTIE/eslint/grep-any-$VERSION.txt") ; eslint-disable : $(wc -l < "$SORTIE/eslint/eslint-disable-$VERSION.txt" | tr -d ' ')"
fi

# --- build : build de production -------------------------------------------------
if a_faire build; then
  echo "== Build de production Angular (npx ng build --configuration production)"
  rm -rf "$SORTIE/build"; mkdir -p "$SORTIE/build" "$TRAVAIL/build"
  entete build
  node_v0 build
  export NG_CLI_ANALYTICS=false
  git archive "$COMMIT" "$CLIENT_DIR" | tar -x -C "$TRAVAIL/build"
  ( cd "$TRAVAIL/build/$CLIENT_DIR" && npm ci --legacy-peer-deps --no-audit --no-fund ) \
    > "$SORTIE/build/npm-ci.log" 2>&1 || { tail -30 "$SORTIE/build/npm-ci.log"; exit 1; }
  ( cd "$TRAVAIL/build/$CLIENT_DIR" && echo "Angular CLI $(npx ng version 2>/dev/null | grep -E '^Angular CLI' | awk '{print $3}')" ) \
    | tee -a "$SORTIE/versions-build.txt"
  # Code de sortie gardé : un build en échec est une mesure, pas une panne du script.
  set +e
  ( cd "$TRAVAIL/build/$CLIENT_DIR" && npx ng build --configuration production ) \
    > "$SORTIE/build/ng-build-$VERSION.txt" 2>&1
  echo $? > "$SORTIE/build/ng-build-$VERSION.code"
  set -e
  echo "  code de sortie : $(cat "$SORTIE/build/ng-build-$VERSION.code")"
fi

# --- web : Lighthouse + axe (poste) ------------------------------------------------
if a_faire web; then
  echo "== Lighthouse + axe (5 pages, mêmes réglages que v0)"
  node_assez_recent() { node -e "const [a,b]=process.versions.node.split('.').map(Number);const [x,y]='$NODE_WEB_MIN'.split('.').map(Number);process.exit(a>x||(a===x&&b>=y)?0:1)"; }
  [ -n "${CHROME_PATH:-}" ] && [ -e "$CHROME_PATH" ] || { echo "CHROME_PATH (chrome.exe) attendu"; exit 1; }
  [ -n "${LH_EMAIL:-}" ] && [ -n "${LH_PASSWORD:-}" ] || { echo "LH_EMAIL et LH_PASSWORD (compte client de test) attendus"; exit 1; }
  node_assez_recent || { echo "Node $NODE_WEB_MIN ou plus attendu (Lighthouse 13.7.0), trouvé $(node --version)"; exit 1; }
  curl -fsS -m 10 -o /dev/null "$LH_BASE_URL/" || { echo "Client injoignable sur $LH_BASE_URL (lancer la version de $REF d'abord)"; exit 1; }
  curl -fsS -m 10 -o /dev/null "${LH_API_URL}actuator/health" || { echo "API injoignable sur $LH_API_URL"; exit 1; }
  # L'application lancée doit être celle de REF : elle est servie depuis ce dossier, dont le code doit être celui de REF.
  if ! git diff --quiet "$COMMIT" -- api/src "$CLIENT_DIR/src" "$CLIENT_DIR/angular.json" "$CLIENT_DIR/package.json"; then
    echo "Le code de ce dossier n'est pas celui de $REF ($COMMIT) : l'application lancée ne serait pas la version mesurée"; exit 1
  fi
  rm -rf "$SORTIE/lighthouse" "$SORTIE/axe"; mkdir -p "$SORTIE/lighthouse" "$SORTIE/axe" "$TRAVAIL/web"
  entete web
  echo "Code servi : ce dossier, identique à $REF pour api/src et $CLIENT_DIR (src, angular.json, package.json)" >> "$SORTIE/versions-web.txt"
  echo "Chrome : $CHROME_PATH ; client $LH_BASE_URL ; API $LH_API_URL" >> "$SORTIE/versions-web.txt"
  cp outils/lighthouse-mesure/package.json outils/lighthouse-mesure/package-lock.json outils/lighthouse-mesure/*.mjs "$TRAVAIL/web/"
  ( cd "$TRAVAIL/web" && npm ci --silent --no-audit --no-fund )
  # MSYS_NO_PATHCONV : sous Git Bash, les chemins « /client/... » ne doivent pas devenir des chemins Windows.
  # shellcheck disable=SC2086
  MSYS_NO_PATHCONV=1 node "$TRAVAIL/web/lh-connecte.mjs" "$SORTIE/lighthouse" $PAGES | tee "$SORTIE/lighthouse/pages.txt"
  # shellcheck disable=SC2086
  MSYS_NO_PATHCONV=1 node "$TRAVAIL/web/axe-pages.mjs" "$SORTIE/axe" $PAGES
fi

# --- Tableau v0 -> v1 -> seuil -----------------------------------------------------
echo "== Tableau v0 -> $VERSION"
"$PY" scripts/mesure_v1_resume_firas.py --v0 "$V0" --sortie "$SORTIE" --version "$VERSION" \
  --ref "$REF" --commit "$COMMIT" --officiel "$OFFICIEL" | tee "$SORTIE/resume-firas-$VERSION.md"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && cat "$SORTIE/resume-firas-$VERSION.md" >> "$GITHUB_STEP_SUMMARY"

if [ "${COPIER:-0}" = "1" ]; then
  [ "$OFFICIEL" != non ] || { echo "COPIER=1 refusé : $REF n'est pas v1-final (chiffres d'essai)"; exit 1; }
  D="docs/mesures/$VERSION/web"
  mkdir -p "$D"
  for x in sonarqube eslint build lighthouse axe; do
    [ -d "$SORTIE/$x" ] && rm -rf "${D:?}/$x" && cp -r "$SORTIE/$x" "$D/"
  done
  rm -f "$D"/sonarqube/npm-ci.log "$D"/build/npm-ci.log
  cp "$SORTIE"/versions-*.txt "$SORTIE/resume-firas-$VERSION.md" "$D/"
  echo "== Copié dans $D (à relire puis commiter dans une PR)"
fi
echo "== Terminé. Sorties dans $SORTIE"
