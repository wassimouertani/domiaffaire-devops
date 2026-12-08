#!/usr/bin/env bash
# Mesures v0 d'Ines : M5 (tests + JaCoCo), S2 et S1 (tests de caractérisation + témoin), ISO 5055 (sonarqube-iso5055).
# Rapports et valeurs officielles : docs/mesures/v0/{tests,securite-tests/s1,securite-tests/s2,iso5055}/.
# À la fin, le script compare chaque résultat avec ces fichiers et écrit « identique » ou « DIFFÉRENT ».
#
# À lancer depuis la racine du dépôt (Linux, Git Bash, ou le service `analyse` du compose) :
#   export SONAR_TOKEN=...            # jeton SonarQube (jamais dans un fichier du dépôt)
#   bash scripts/analyse-ines.sh
#
# Il faut : git, Java 17, Docker (Testcontainers démarre mongo:6.0), Python 3, curl, et un SonarQube 26.10.0.133078
# où les projets domiaffaire-api-v0 et domiaffaire-web-v0 ont déjà été analysés avec le profil DomiAffaire
# (fichier d'équipe, étape 5.5). Le script n'écrit rien dans docs/ : les sorties vont dans $SORTIE.
#
# Variables (toutes facultatives sauf SONAR_TOKEN) :
#   SONAR_HOST_URL  défaut http://localhost:9000
#   JWT_SECRET      clé Base64 pour les tests ; si absente, une clé aléatoire est créée en mémoire (jamais écrite)
#   SORTIE          défaut ./analyse-sortie/ines (dossier hors docs/, à ne pas commiter)
#   MAVEN_REPO      dépôt Maven local, défaut ~/.m2/repository (pour l'agent JaCoCo de M5)

set -euo pipefail

# Versions fixées
REF_OUTILLAGE=04b07b92974060df61b7899b988992502d462b54   # v0-baseline + bloc pom.xml seul (M5 v0, 0 test)
REF_TESTS=a07a4dca8a2845ae0a88c84919fdc30b2eae0f0f       # + tests S2 (13), S1 (4) et témoin (2), branche test/mesure-v0-ines
ISO_DEPOT=https://github.com/inesCherif/sonarqube-iso5055
ISO_COMMIT=eeeb61f
JACOCO_VERSION=0.8.11
SONAR_VERSION=26.10.0.133078
PROJETS="domiaffaire-api-v0 domiaffaire-web-v0"
DOCS="$PWD/docs/mesures/v0"

: "${SONAR_TOKEN:?Définir SONAR_TOKEN (jeton SonarQube) avant de lancer le script}"
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/ines}"
MAVEN_REPO="${MAVEN_REPO:-$HOME/.m2/repository}"
TRAVAIL="$(mktemp -d)"
mkdir -p "$SORTIE"/{tests,s1,s2,iso5055}
export SONAR_TOKEN PYTHONIOENCODING=utf-8
export JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 | tr -d '\n')}"
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx384m}"

PY=""
for c in python3 python; do
  if "$c" -c 'import sys; sys.exit(sys.version_info < (3, 8))' 2>/dev/null; then PY=$c; break; fi
done
[ -n "$PY" ] || { echo "Python 3.8 ou plus attendu"; exit 1; }

nettoyer() {
  git worktree remove --force "$TRAVAIL/outillage" 2>/dev/null || true
  git worktree remove --force "$TRAVAIL/tests" 2>/dev/null || true
  rm -rf "$TRAVAIL"
}
trap nettoyer EXIT

sonar() { curl -fsS -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/$1"; }

echo "== Vérifications"
java -version 2>&1 | head -1 | tee "$SORTIE/versions.txt"
grep -q '"17\.' <(java -version 2>&1) || { echo "Java 17 attendu (Spring Boot 3.1, contrat)"; exit 1; }
docker version --format 'Docker {{.Server.Version}}' | tee -a "$SORTIE/versions.txt"
"$PY" --version 2>&1 | tee -a "$SORTIE/versions.txt"
v=$(curl -fsS "$SONAR_HOST_URL/api/server/version")
echo "SonarQube $v" | tee -a "$SORTIE/versions.txt"
[ "$v" = "$SONAR_VERSION" ] || { echo "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }
for p in $PROJETS; do
  n=$(sonar "project_analyses/search?project=$p&ps=1" | grep -c '"date"' || true)
  [ "$n" -ge 1 ] || { echo "Projet $p sans analyse : faire d'abord l'étape 5.5"; exit 1; }
done
git fetch -q origin || true
git cat-file -e "$REF_OUTILLAGE^{commit}" && git cat-file -e "$REF_TESTS^{commit}" \
  || { echo "Commits de test absents : git fetch origin test/mesure-v0-ines"; exit 1; }

echo "== M5 : outillage seul, avant tout test (valeur v0 = 0 test, 0 %)"
git worktree add -q --detach "$TRAVAIL/outillage" "$REF_OUTILLAGE"
( cd "$TRAVAIL/outillage/api" && bash ./mvnw -B test ) > "$SORTIE/tests/surefire-v0.txt" 2>&1
grep -E "No tests to run|Tests run:|JaCoCo|BUILD" "$SORTIE/tests/surefire-v0.txt" || true
# Sans test, JaCoCo n'écrit pas de rapport : on démarre Java une fois avec l'agent, sans lancer l'application,
# puis on fait le rapport (méthode expliquée dans docs/mesures/v0/tests/m5-v0.md).
AGENT="$MAVEN_REPO/org/jacoco/org.jacoco.agent/$JACOCO_VERSION/org.jacoco.agent-$JACOCO_VERSION-runtime.jar"
( cd "$TRAVAIL/outillage/api" \
  && java -javaagent:"$AGENT"=destfile=target/jacoco.exec -version 2>/dev/null \
  && bash ./mvnw -B jacoco:report ) > "$SORTIE/tests/jacoco-report-v0.txt" 2>&1
cp "$TRAVAIL/outillage/api/target/site/jacoco/jacoco."{csv,xml} "$SORTIE/tests/"

echo "== S2 (13 routes), S1 (4 cas) et témoin (2 requêtes) : tests de caractérisation"
git worktree add -q --detach "$TRAVAIL/tests" "$REF_TESTS"
( cd "$TRAVAIL/tests/api" && bash ./mvnw -B test ) > "$SORTIE/tests/mvnw-test-s1-s2.txt" 2>&1
grep -E "Tests run:|BUILD" "$SORTIE/tests/mvnw-test-s1-s2.txt" | tail -5
M="$TRAVAIL/tests/api/target"
cp "$M/mesures/s2-v0.csv" "$M/mesures/temoin-v0.csv" "$M/surefire-reports/"*S2IntegriteTest.txt \
   "$M/surefire-reports/"*TemoinSecuriteTest.txt "$SORTIE/s2/"
cp "$M/mesures/s1-v0.csv" "$M/surefire-reports/"*S1ConfidentialiteTest.txt "$SORTIE/s1/"

echo "== S1 : vulnérabilités, note de sécurité et hotspots dans SonarQube"
for p in $PROJETS; do
  sonar "measures/component?component=$p&metricKeys=vulnerabilities,security_rating,security_hotspots,security_hotspots_reviewed,security_review_rating,ncloc" \
    > "$SORTIE/s1/sonar-measures-$p.json"
  sonar "issues/search?componentKeys=$p&types=VULNERABILITY&issueStatuses=OPEN,CONFIRMED&ps=500" \
    > "$SORTIE/s1/sonar-vulns-$p.json"
  sonar "hotspots/search?project=$p&ps=500" > "$SORTIE/s1/sonar-hotspots-$p.json"
done
sonar "qualitygates/show?name=Sonar%20way" > "$SORTIE/s1/sonar-qg-sonarway.json"

echo "== ISO 5055 : sonarqube-iso5055 @ $ISO_COMMIT (sans changement), puis valeur retenue"
git clone -q "$ISO_DEPOT" "$TRAVAIL/iso" && git -C "$TRAVAIL/iso" checkout -q "$ISO_COMMIT"
ISO_OK=0
for p in $PROJETS; do
  court=${p#domiaffaire-}; court=${court%-v0}
  "$PY" "$TRAVAIL/iso/iso5055_report.py" --project "$p" --url "$SONAR_HOST_URL" --details \
    --json "$SORTIE/iso5055/iso5055-$court-v0.json" > "$SORTIE/iso5055/iso5055-$court-v0.txt"
  # L'outil a deux erreurs de comptage (docs/mesures/v0/iso5055/iso5055-v0.md) : on garde sa sortie brute,
  # et on calcule la valeur retenue à côté (chaque problème une fois par caractéristique, par sa clé SonarQube).
  "$PY" scripts/iso5055_compter.py --outil "$SORTIE/iso5055/iso5055-$court-v0.json" \
    --cwes "$TRAVAIL/iso/iso5055-cwes.json" --url "$SONAR_HOST_URL" \
    --json "$SORTIE/iso5055/iso5055-$court-v0-retenu.json" \
    --comparer "$DOCS/iso5055/iso5055-$court-v0-retenu.json" | tee "$SORTIE/iso5055/iso5055-$court-v0-retenu.txt" \
    || ISO_OK=1
done

echo
echo "== Comparaison avec docs/mesures/v0"
ECARTS=0
verifier() {  # $1 = ce qu'on compare, puis la commande qui réussit si c'est égal
  local nom=$1; shift
  if "$@" >/dev/null 2>&1; then echo "  identique  $nom"; else echo "  DIFFÉRENT  $nom"; ECARTS=$((ECARTS + 1)); fi
}
memes_mesures() {  # même valeur pour chaque métrique SonarQube des deux fichiers
  "$PY" -c 'import json, sys
v = [sorted((m["metric"], m.get("value")) for m in json.load(open(f, encoding="utf-8"))["component"]["measures"])
     for f in sys.argv[1:3]]
sys.exit(v[0] != v[1])' "$1" "$2"
}
verifier "M5 nombre de tests (0)" grep -q "No tests to run" "$SORTIE/tests/surefire-v0.txt"
# Lignes triées : l'ordre des classes dépend du système de fichiers (Windows ou Linux), pas la couverture.
verifier "M5 couverture JaCoCo (tests/jacoco-v0/jacoco.csv)"   diff -q <(tr -d '\r' < "$SORTIE/tests/jacoco.csv" | sort) <(tr -d '\r' < "$DOCS/tests/jacoco-v0/jacoco.csv" | sort)
verifier "S2 (securite-tests/s2/s2-v0.csv)"   diff -q --strip-trailing-cr "$SORTIE/s2/s2-v0.csv" "$DOCS/securite-tests/s2/s2-v0.csv"
verifier "Témoin (securite-tests/s2/temoin-v0.csv)"   diff -q --strip-trailing-cr "$SORTIE/s2/temoin-v0.csv" "$DOCS/securite-tests/s2/temoin-v0.csv"
verifier "S1 tests (securite-tests/s1/s1-v0.csv)"   diff -q --strip-trailing-cr "$SORTIE/s1/s1-v0.csv" "$DOCS/securite-tests/s1/s1-v0.csv"
for p in $PROJETS; do
  verifier "S1 SonarQube $p (vulnérabilités, note, hotspots)"     memes_mesures "$SORTIE/s1/sonar-measures-$p.json" "$DOCS/securite-tests/s1/sonar-measures-$p.json"
done
verifier "ISO 5055 valeur retenue (iso5055/iso5055-*-v0-retenu.json)" test "$ISO_OK" -eq 0

echo
if [ "$ECARTS" -eq 0 ]; then
  echo "== Terminé : tous les chiffres sont les mêmes que dans docs/mesures/v0. Sorties dans $SORTIE"
else
  echo "== Terminé avec $ECARTS différence(s). Sorties dans $SORTIE"
  exit 1
fi
