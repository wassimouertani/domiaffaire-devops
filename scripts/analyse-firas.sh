#!/usr/bin/env bash
# Mesures v0/v1 de Firas : M3, M4 (SonarQube + ESLint + grep any), web (Lighthouse + axe).
# Variables :
#   V0_DIR            dossier du code mesuré (défaut ../v0)
#   OUT               dossier des résultats (défaut docs/mesures/v0/web)
#   SONAR_HOST_URL    défaut http://localhost:9000      SONAR_TOKEN  (obligatoire pour SonarQube)
#   CHROME_PATH       Chrome pour Lighthouse/axe        LH_EMAIL, LH_PASSWORD (compte client de test)
#   LH_BASE_URL       défaut http://localhost:4200      LH_API_URL   défaut http://localhost:8080/
# Prérequis : les analyses SonarQube domiaffaire-api-v0 / domiaffaire-web-v0 ont tourné ; v0 tourne (API + ng serve).
set -euo pipefail
cd "$(dirname "$0")/.."
V0_DIR="${V0_DIR:-../v0}"
OUT="${OUT:-docs/mesures/v0/web}"
S="${SONAR_HOST_URL:-http://localhost:9000}"
mkdir -p "$OUT/sonarqube" "$OUT/lighthouse" "$OUT/axe"

echo "== 1. SonarQube M3/M4 (API web) =="
if [ -n "${SONAR_TOKEN:-}" ]; then
  q() { curl -fsS -u "$SONAR_TOKEN:" "$S/api/$1"; }
  q "system/status"                                                                   > "$OUT/sonarqube/version.json"
  q "issues/search?componentKeys=domiaffaire-api-v0&rules=java:S106,java:S4507&ps=500" > "$OUT/sonarqube/m3-api-s106-s4507.json"
  q "issues/search?componentKeys=domiaffaire-api-v0&rules=java:S3776&ps=500"           > "$OUT/sonarqube/m3-api-s3776.json"
  q "issues/search?componentKeys=domiaffaire-api-v0&rules=java:S1541&ps=500"           > "$OUT/sonarqube/m3-api-s1541.json"
  q "issues/search?componentKeys=domiaffaire-web-v0&rules=typescript:S3776&ps=500"     > "$OUT/sonarqube/m3-web-s3776.json"
  q "issues/search?componentKeys=domiaffaire-web-v0&rules=typescript:S1541&ps=500"     > "$OUT/sonarqube/m3-web-s1541.json"
  for p in api web; do
    q "measures/component?component=domiaffaire-$p-v0&metricKeys=sqale_debt_ratio,sqale_index,sqale_rating,ncloc" > "$OUT/sonarqube/m4-$p.json"
  done
  q "qualityprofiles/backup?language=java&qualityProfile=DomiAffaire" > "$OUT/sonarqube/profil-DomiAffaire-java.xml"
  q "qualityprofiles/backup?language=ts&qualityProfile=DomiAffaire"   > "$OUT/sonarqube/profil-DomiAffaire-ts.xml"
else
  echo "SONAR_TOKEN absent : étape SonarQube sautée"
fi

echo "== 2. ESLint (no-console, no-explicit-any) =="
( cd outils/eslint-mesure && npm ci --silent )
outils/eslint-mesure/node_modules/.bin/eslint --no-eslintrc \
  -c outils/eslint-mesure/.eslintrc.json --resolve-plugins-relative-to outils/eslint-mesure \
  -f json "$V0_DIR/web-client-07-06-2024/src/**/*.ts" > "$OUT/eslint-v0.json" || true
node -e "const r=require('./$OUT/eslint-v0.json');const c={};r.forEach(f=>f.messages.forEach(m=>c[m.ruleId]=(c[m.ruleId]||0)+1));console.log(c)" \
  | tee "$OUT/eslint-v0-resume.txt"

echo "== 3. grep any (commande du contrat) =="
( cd "$V0_DIR/web-client-07-06-2024" && grep -rEo ':\s*any\b|<any>|as any|any\[\]' --include=*.ts src | wc -l ) \
  | tee "$OUT/grep-any-v0.txt"

echo "== 4. Lighthouse + axe (5 pages) =="
if [ -n "${CHROME_PATH:-}" ] && [ -n "${LH_PASSWORD:-}" ]; then
  ( cd outils/lighthouse-mesure && npm ci --silent )
  PAGES="accueil:/ inscription:/register domiciliation:/client/domiciliation-request blog:/client/all-blogs espace-client:/client/profile"
  node outils/lighthouse-mesure/lh-connecte.mjs "$OUT/lighthouse" $PAGES
  node outils/lighthouse-mesure/axe-pages.mjs  "$OUT/axe"        $PAGES
else
  echo "CHROME_PATH ou LH_PASSWORD absent : étape web sautée"
fi
echo "Résultats dans $OUT"
