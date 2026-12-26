#!/usr/bin/env bash
# Re-mesure v1 d'Ines (phase Control, §5.2) : M5 (tests + JaCoCo), S1, S2 et ISO 5055, avec les mêmes outils et
# les mêmes réglages que v0 (docs/mesures/v0, scripts/analyse-ines.sh), puis tableau v0 -> v1 -> seuil du contrat.
#
#   bash scripts/mesure-v1-ines.sh                    # mesure officielle : tag v1-final
#   REF=HEAD bash scripts/mesure-v1-ines.sh           # essai sur un autre commit (chiffres NON officiels)
#
# Lancé aussi par le workflow .github/workflows/mesure-v1.yml (push du tag v1-final, ou à la main).
#
# Il faut : git, Java 17, Docker (Testcontainers démarre mongo:6.0, le scanner du client tourne en conteneur),
# Node 20 (npm), Python 3, curl, et SonarQube 26.10.0.133078 sur SONAR_HOST_URL :
#   - serveur neuf (docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube) : préparé ici (profil DomiAffaire, jeton en mémoire) ;
#   - serveur déjà préparé : donner SONAR_TOKEN.
# Mêmes réglages que v0 : même profil DomiAffaire, même plugin Maven et même image du scanner (versions lues dans
# scripts/preparer-sonarqube.sh), code pris par git archive (pas de .git, donc pas de blame), pas de rapport de
# couverture envoyé à SonarQube, client analysé avec node_modules et -Dsonar.sources=src, même outil
# sonarqube-iso5055 @ eeeb61f et même correction de comptage (scripts/iso5055_compter.py).
# Seule différence voulue : les revues de sécurité écrites dans le dépôt (qualite/revues-securite.json, action 24)
# sont appliquées, comme dans le pipeline.
#
# Variables (facultatives) :
#   REF             commit ou tag mesuré, défaut v1-final
#   VERSION         nom de la mesure, défaut v1 (projets SonarQube domiaffaire-api-<VERSION>, domiaffaire-web-<VERSION>)
#   SONAR_HOST_URL  défaut http://localhost:9000
#   SORTIE          défaut ./analyse-sortie/ines-<VERSION> (hors docs/, à ne pas commiter)
#   MESURE_V1_AVANT_TAG=1  mesure v1 de la partie d'Ines sur REF avant le tag v1-final (accord de l'enseignante :
#                   la partie d'Ines est mesurée dès que ses actions sont fusionnées, sans attendre l'équipe)
#   COPIER=1        copie les résultats dans docs/mesures/<VERSION>/ (seulement pour v1-final ou MESURE_V1_AVANT_TAG=1)

set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

REF="${REF:-v1-final}"
VERSION="${VERSION:-v1}"
eval "$(grep -E '^(SONAR_VERSION|SONAR_MAVEN_PLUGIN|SCANNER_IMAGE)=' scripts/preparer-sonarqube.sh)"
ISO_DEPOT=https://github.com/inesCherif/sonarqube-iso5055
ISO_COMMIT=eeeb61f
V0="$PWD/docs/mesures/v0"
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/ines-$VERSION}"
API_KEY="domiaffaire-api-$VERSION"
WEB_KEY="domiaffaire-web-$VERSION"
export SONAR_HOST_URL PYTHONIOENCODING=utf-8
export JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 | tr -d '\n')}"
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx512m}"

PY=""
for c in python3 python; do
  if "$c" -c 'import sys; sys.exit(sys.version_info < (3, 8))' 2>/dev/null; then PY=$c; break; fi
done
[ -n "$PY" ] || { echo "Python 3.8 ou plus attendu"; exit 1; }

COMMIT="$(git rev-parse -q --verify "$REF^{commit}")" \
  || { echo "$REF introuvable (tag v1-final pas encore posé ? git fetch --tags)"; exit 1; }
OFFICIEL=non; [ "$REF" = v1-final ] && OFFICIEL=oui
[ "${MESURE_V1_AVANT_TAG:-0}" = "1" ] && OFFICIEL=avant-tag

TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL" 2>/dev/null || true' EXIT
rm -rf "$SORTIE"/{tests,s1,s2,iso5055}; mkdir -p "$SORTIE"/{tests,s1,s2,iso5055}

echo "== Vérifications"
{
  echo "Mesure $VERSION d'Ines : $REF = $COMMIT (officielle : $OFFICIEL)"
  java -version 2>&1 | head -1
  docker version --format 'Docker {{.Server.Version}}'
  "$PY" --version 2>&1
} | tee "$SORTIE/versions.txt"
grep -q '"17\.' <(java -version 2>&1) || { echo "Java 17 attendu (Spring Boot 3.1, contrat)"; exit 1; }

echo "== Code de $REF (git archive, comme pour v0)"
mkdir -p "$TRAVAIL/tests" "$TRAVAIL/sonar"
git archive "$COMMIT" | tar -x -C "$TRAVAIL/tests"
git archive "$COMMIT" | tar -x -C "$TRAVAIL/sonar"   # copie propre pour SonarQube : pas de rapport JaCoCo dedans

echo "== M5, S1, S2 : tests unitaires + intégration (MongoDB par Testcontainers), puis couverture JaCoCo totale"
# maven.test.failure.ignore : un test en échec est une mesure (comptée dans le tableau), pas une panne du script.
( cd "$TRAVAIL/tests/api" \
  && bash ./mvnw -B -ntp verify -Dmaven.test.failure.ignore=true \
  && bash ./mvnw -B -ntp compile jacoco:merge@fusion jacoco:report@rapport-total ) > "$SORTIE/tests/mvnw-verify.txt" 2>&1 \
  || { tail -40 "$SORTIE/tests/mvnw-verify.txt"; echo "Build ou rapport JaCoCo en échec"; exit 1; }
grep -E "Tests run:.*Fail|BUILD" "$SORTIE/tests/mvnw-verify.txt" | tail -4
T="$TRAVAIL/tests/api/target"
cp -r "$T/surefire-reports" "$T/failsafe-reports" "$SORTIE/tests/"
mkdir -p "$SORTIE/tests/jacoco-$VERSION"
cp "$T/site/jacoco-total/jacoco."{csv,xml} "$SORTIE/tests/jacoco-$VERSION/"
cp "$T/mesures/s2.csv" "$SORTIE/s2/s2-$VERSION.csv"
cp "$T/mesures/temoin-v0.csv" "$SORTIE/s2/temoin-$VERSION.csv"   # nom du fichier fixé dans TemoinSecuriteIT
cp "$T/mesures/s1.csv" "$SORTIE/s1/s1-$VERSION.csv"

echo "== SonarQube $SONAR_VERSION ($SONAR_HOST_URL)"
v="$(curl -fsS -m 10 "$SONAR_HOST_URL/api/server/version")" || { echo "SonarQube injoignable"; exit 1; }
[ "$v" = "$SONAR_VERSION" ] || { echo "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }
echo "SonarQube $v" >> "$SORTIE/versions.txt"
if [ -z "${SONAR_TOKEN:-}" ]; then
  SONAR_TOKEN="$(SANS_V0=1 bash <(tr -d '\r' < scripts/preparer-sonarqube.sh))"
fi
export SONAR_TOKEN
[ -n "${GITHUB_ACTIONS:-}" ] && echo "::add-mask::$SONAR_TOKEN"
sonar() { curl -fsS -m 60 -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/$1"; }
attendre() {  # $1 = fichier report-task.txt
  local id st
  id="$(grep '^ceTaskId=' "$1" | cut -d= -f2)"
  for _ in $(seq 1 120); do
    st="$(sonar "ce/task?id=$id" | grep -o '"status":"[^"]*"' | head -1 | cut -d'"' -f4)"
    case "$st" in SUCCESS) echo "  analyse traitée"; return 0;; FAILED|CANCELED) echo "Analyse $id : $st"; exit 1;; esac
    sleep 5
  done
  echo "Analyse $id non traitée après 10 minutes"; exit 1
}

echo "== Analyse de l'API ($API_KEY), mêmes options que v0"
( cd "$TRAVAIL/sonar/api" && bash ./mvnw -B -ntp -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
    -Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.token="$SONAR_TOKEN" -Dsonar.projectKey="$API_KEY" \
    -Dsonar.projectVersion="$VERSION" -Dsonar.scanner.metadataFilePath="$TRAVAIL/report-task-api.txt" ) \
  > "$SORTIE/s1/sonar-analyse-api.log" 2>&1 || { tail -30 "$SORTIE/s1/sonar-analyse-api.log"; exit 1; }
attendre "$TRAVAIL/report-task-api.txt"

echo "== Analyse du client ($WEB_KEY), mêmes options que v0"
( cd "$TRAVAIL/sonar/web-client-07-06-2024" && npm ci --legacy-peer-deps --ignore-scripts --no-audit --no-fund ) \
  > "$SORTIE/s1/npm-ci.log" 2>&1 || { tail -30 "$SORTIE/s1/npm-ci.log"; exit 1; }
# Code copié dans le conteneur (pas de -v) ; host-gateway : le conteneur joint SonarQube sur l'hôte (Linux et Windows).
cid="$(MSYS_NO_PATHCONV=1 docker create --user root --add-host=host.docker.internal:host-gateway \
  --entrypoint sonar-scanner -w /usr/src "$SCANNER_IMAGE" \
  -Dsonar.host.url="${SONAR_HOST_URL/localhost/host.docker.internal}" -Dsonar.token="$SONAR_TOKEN" \
  -Dsonar.projectKey="$WEB_KEY" -Dsonar.projectVersion="$VERSION" -Dsonar.sources=src \
  -Dsonar.scanner.metadataFilePath=/tmp/report-task.txt)"
MSYS_NO_PATHCONV=1 docker cp "$TRAVAIL/sonar/web-client-07-06-2024/." "$cid:/usr/src/" >/dev/null
if ! docker start -a "$cid" > "$SORTIE/s1/sonar-analyse-web.log" 2>&1; then
  tail -30 "$SORTIE/s1/sonar-analyse-web.log"; docker rm -f "$cid" >/dev/null; exit 1
fi
MSYS_NO_PATHCONV=1 docker cp "$cid:/tmp/report-task.txt" "$TRAVAIL/report-task-web.txt" >/dev/null
docker rm -f "$cid" >/dev/null
attendre "$TRAVAIL/report-task-web.txt"

echo "== Revues de sécurité du dépôt à $REF (qualite/revues-securite.json)"
REVUES="$TRAVAIL/sonar/qualite/revues-securite.json"
if [ -f "$REVUES" ]; then
  for k in "$API_KEY" "$WEB_KEY"; do "$PY" scripts/sonar_ci.py revues "$REVUES" --projet "$k"; done | tee "$SORTIE/s1/revues.txt"
  sleep 10   # SonarQube recalcule les mesures après une alerte acceptée
else
  echo "  aucune revue à $REF" | tee "$SORTIE/s1/revues.txt"
fi

echo "== S1 : vulnérabilités, note de sécurité et hotspots (mêmes requêtes que v0)"
for p in "$API_KEY" "$WEB_KEY"; do
  sonar "measures/component?component=$p&metricKeys=vulnerabilities,security_rating,security_hotspots,security_hotspots_reviewed,security_review_rating,ncloc" \
    > "$SORTIE/s1/sonar-measures-$p.json"
  sonar "issues/search?componentKeys=$p&types=VULNERABILITY&issueStatuses=OPEN,CONFIRMED&ps=500" > "$SORTIE/s1/sonar-vulns-$p.json"
  sonar "hotspots/search?project=$p&ps=500" > "$SORTIE/s1/sonar-hotspots-$p.json"
  # S3 (Wassim) : même requête CWE-798 qu'à v0 (scripts/analyse-wassim.sh), lue par scripts/mesure-v1-wassim.sh
  sonar "issues/search?componentKeys=$p&cwe=798&ps=500" > "$SORTIE/s1/sonar-cwe798-$p.json"
done

echo "== ISO 5055 : sonarqube-iso5055 @ $ISO_COMMIT, valeur retenue, écart avec v0"
git clone -q "$ISO_DEPOT" "$TRAVAIL/iso" && git -C "$TRAVAIL/iso" checkout -q "$ISO_COMMIT"
for partie in api web; do
  p="domiaffaire-$partie-$VERSION"
  "$PY" "$TRAVAIL/iso/iso5055_report.py" --project "$p" --url "$SONAR_HOST_URL" --details \
    --json "$SORTIE/iso5055/iso5055-$partie-$VERSION.json" > "$SORTIE/iso5055/iso5055-$partie-$VERSION.txt"
  "$PY" scripts/iso5055_compter.py --outil "$SORTIE/iso5055/iso5055-$partie-$VERSION.json" \
    --cwes "$TRAVAIL/iso/iso5055-cwes.json" --url "$SONAR_HOST_URL" \
    --json "$SORTIE/iso5055/iso5055-$partie-$VERSION-retenu.json" > "$SORTIE/iso5055/iso5055-$partie-$VERSION-retenu.txt"
  "$PY" scripts/sonar_ci.py iso-ecart "$V0/iso5055/iso5055-$partie-v0-retenu.json" \
    "$SORTIE/iso5055/iso5055-$partie-$VERSION-retenu.json" > "$SORTIE/iso5055/ecart-$partie-v0-$VERSION.txt" || true
done

echo "== Tableau v0 -> $VERSION"
"$PY" scripts/mesure_v1_resume.py --v0 "$V0" --sortie "$SORTIE" --version "$VERSION" \
  --ref "$REF" --commit "$COMMIT" --officiel "$OFFICIEL" | tee "$SORTIE/resume-ines-$VERSION.md"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && cat "$SORTIE/resume-ines-$VERSION.md" >> "$GITHUB_STEP_SUMMARY"

if [ "${COPIER:-0}" = "1" ]; then
  [ "$OFFICIEL" != non ] || { echo "COPIER=1 refusé : $REF n'est pas v1-final (chiffres d'essai)"; exit 1; }
  D="docs/mesures/$VERSION"
  mkdir -p "$D"/{tests,securite-tests/s1,securite-tests/s2,iso5055}
  cp -r "$SORTIE/tests/jacoco-$VERSION" "$D/tests/"
  cp "$SORTIE/tests/mvnw-verify.txt" "$D/tests/"
  cp "$SORTIE/s1/"*.csv "$SORTIE/s1/"*.json "$SORTIE/s1/revues.txt" "$D/securite-tests/s1/"
  cp "$SORTIE/s2/"*.csv "$D/securite-tests/s2/"
  cp "$SORTIE/iso5055/"* "$D/iso5055/"
  cp "$SORTIE/resume-ines-$VERSION.md" "$D/"
  cp "$SORTIE/versions.txt" "$D/versions-ines.txt"
  echo "== Copié dans $D (à relire puis commiter dans une PR)"
fi
echo "== Terminé. Sorties dans $SORTIE"
