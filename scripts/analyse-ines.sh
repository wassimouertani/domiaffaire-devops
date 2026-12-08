#!/usr/bin/env bash
# Mesures v0 d'Ines : M5 (tests + JaCoCo), S2 et S1 (tests de caractérisation), ISO 5055 (sonarqube-iso5055).
# Rapports et valeurs officielles : docs/mesures/v0/{tests,securite-tests/s1,securite-tests/s2,iso5055}/.
#
# À lancer depuis la racine du dépôt (Git Bash ou Linux) :
#   export SONAR_TOKEN=...            # jeton SonarQube (jamais dans un fichier du dépôt)
#   bash scripts/analyse-ines.sh
#
# Il faut : git, Java 17, Docker (Testcontainers démarre mongo:6.0), Python 3.11, et un SonarQube 26.10.0.133078
# où les projets domiaffaire-api-v0 et domiaffaire-web-v0 ont déjà été analysés avec le profil DomiAffaire
# (fichier d'équipe, étape 5.5). Le script n'écrit rien dans docs/ : les sorties vont dans $SORTIE.
#
# Variables (toutes facultatives sauf SONAR_TOKEN) :
#   SONAR_HOST_URL  défaut http://localhost:9000
#   JWT_SECRET      clé Base64 pour les tests ; si absente, une clé aléatoire est créée en mémoire (jamais écrite)
#   SORTIE          défaut ./analyse-sortie/ines (dossier hors docs/, à ne pas commiter)

set -euo pipefail

# Versions fixées
REF_OUTILLAGE=04b07b92974060df61b7899b988992502d462b54   # v0-baseline + bloc pom.xml seul (M5 v0, 0 test)
REF_TESTS=e65bcde9d19e20080a905ec0b88eee306584e4f2       # + tests S2 (13) et S1 (4), branche test/mesure-v0-ines
ISO_DEPOT=https://github.com/inesCherif/sonarqube-iso5055
ISO_COMMIT=eeeb61f
SONAR_VERSION=26.10.0.133078
PROJETS="domiaffaire-api-v0 domiaffaire-web-v0"

: "${SONAR_TOKEN:?Définir SONAR_TOKEN (jeton SonarQube) avant de lancer le script}"
SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/ines}"
TRAVAIL="$(mktemp -d)"
mkdir -p "$SORTIE"/{tests,s1,s2,iso5055}
export SONAR_TOKEN
export JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 | tr -d '\n')}"
export MAVEN_OPTS="${MAVEN_OPTS:--Xmx384m}"

nettoyer() {
  git worktree remove --force "$TRAVAIL/outillage" 2>/dev/null || true
  git worktree remove --force "$TRAVAIL/tests" 2>/dev/null || true
  rm -rf "$TRAVAIL"
}
trap nettoyer EXIT

echo "== Vérifications"
java -version 2>&1 | head -1 | tee "$SORTIE/versions.txt"
grep -q '"17\.' <(java -version 2>&1) || { echo "Java 17 attendu (Spring Boot 3.1, contrat)"; exit 1; }
docker version --format 'Docker {{.Server.Version}}' | tee -a "$SORTIE/versions.txt"
python --version 2>&1 | tee -a "$SORTIE/versions.txt"
v=$(curl -fsS "$SONAR_HOST_URL/api/server/version")
echo "SonarQube $v" | tee -a "$SORTIE/versions.txt"
[ "$v" = "$SONAR_VERSION" ] || { echo "SonarQube $SONAR_VERSION attendu, trouvé $v"; exit 1; }
for p in $PROJETS; do
  n=$(curl -fsS -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/project_analyses/search?project=$p&ps=1" | grep -c '"date"' || true)
  [ "$n" -ge 1 ] || { echo "Projet $p sans analyse : faire d'abord l'étape 5.5"; exit 1; }
done
git fetch -q origin || true
git cat-file -e "$REF_OUTILLAGE^{commit}" && git cat-file -e "$REF_TESTS^{commit}" \
  || { echo "Commits de test absents : git fetch origin test/mesure-v0-ines"; exit 1; }

echo "== M5 : outillage seul, avant tout test (valeur v0 = 0 test)"
git worktree add -q --detach "$TRAVAIL/outillage" "$REF_OUTILLAGE"
( cd "$TRAVAIL/outillage/api" && ./mvnw -B test ) > "$SORTIE/tests/surefire-v0.txt" 2>&1
grep -E "No tests to run|Tests run:|JaCoCo|BUILD" "$SORTIE/tests/surefire-v0.txt" || true

echo "== S2 (13 routes) et S1 (4 cas) : tests de caractérisation + JaCoCo"
git worktree add -q --detach "$TRAVAIL/tests" "$REF_TESTS"
( cd "$TRAVAIL/tests/api" && ./mvnw -B test ) > "$SORTIE/tests/mvnw-test-s1-s2.txt" 2>&1
grep -E "Tests run:|BUILD" "$SORTIE/tests/mvnw-test-s1-s2.txt" | tail -4
cp "$TRAVAIL/tests/api/target/mesures/s2-v0.csv" "$SORTIE/s2/"
cp "$TRAVAIL/tests/api/target/mesures/s1-v0.csv" "$SORTIE/s1/"
cp "$TRAVAIL/tests/api/target/surefire-reports/"*S2IntegriteTest.txt "$SORTIE/s2/"
cp "$TRAVAIL/tests/api/target/surefire-reports/"*S1ConfidentialiteTest.txt "$SORTIE/s1/"
if [ -d "$TRAVAIL/tests/api/target/site/jacoco" ]; then
  cp "$TRAVAIL/tests/api/target/site/jacoco/jacoco."{csv,xml} "$SORTIE/tests/"
fi

echo "== S1 : vulnérabilités, note de sécurité et hotspots dans SonarQube"
for p in $PROJETS; do
  curl -fsS -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/measures/component?component=$p&metricKeys=vulnerabilities,security_rating,security_hotspots,security_hotspots_reviewed,ncloc,coverage" \
    > "$SORTIE/s1/sonar-measures-$p.json"
  curl -fsS -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/issues/search?componentKeys=$p&types=VULNERABILITY&issueStatuses=OPEN,CONFIRMED&ps=500" \
    > "$SORTIE/s1/sonar-vulns-$p.json"
done

echo "== ISO 5055 : sonarqube-iso5055 @ $ISO_COMMIT"
git clone -q "$ISO_DEPOT" "$TRAVAIL/iso" && git -C "$TRAVAIL/iso" checkout -q "$ISO_COMMIT"
for p in $PROJETS; do
  court=${p#domiaffaire-}
  python "$TRAVAIL/iso/iso5055_report.py" --project "$p" --url "$SONAR_HOST_URL" --details \
    --json "$SORTIE/iso5055/iso5055-$court.json" > "$SORTIE/iso5055/iso5055-$court.txt"
  head -12 "$SORTIE/iso5055/iso5055-$court.txt"
done

echo "== Terminé. Sorties dans $SORTIE"
echo "À comparer avec docs/mesures/v0/ (lire iso5055/iso5055-v0.md : 2 corrections de comptage faites à la main)."
