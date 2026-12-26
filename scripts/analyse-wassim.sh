#!/usr/bin/env bash
# Mesures v0 de Wassim : S3 Authenticité (Gitleaks + règle dédiée, CWE-798 SonarQube, tests HTTP) et
# S4 Résistance (npm audit, Trivy, bypassSecurityTrustHtml).
# Rapports et valeurs officielles : docs/mesures/v0/securite/ et docs/mesures/v0/securite-tests/s3/.
# À la fin, le script compare chaque résultat avec ces fichiers et écrit « identique » ou « DIFFÉRENT ».
#
# À lancer depuis la racine du dépôt (service `analyse` du compose, ou Linux / Git Bash avec les mêmes outils) :
#   docker compose --env-file .env --env-file infra/env/v0.env run --rm analyse scripts/analyse-wassim.sh
#   (sans infra/env/v0.env, API_URL vise une adresse inexistante : les tests HTTP S3 sont sautés)
#
# Il faut : git, gitleaks 8.30.1, trivy 0.77.0, Node 20 (npm), Java 17, Python 3, curl (tous dans l'image `analyse`).
# Le script n'écrit rien dans docs/ : les sorties vont dans $SORTIE.
#
# Variables (toutes facultatives) :
#   SONAR_TOKEN     jeton SonarQube en lecture ; sans lui, la partie CWE-798 est sautée
#   SONAR_HOST_URL  défaut http://localhost:9000
#   API_URL         API v0 lancée (docker compose --env-file .env --env-file infra/env/v0.env up) ;
#                   si elle ne répond pas, les tests HTTP S3 sont sautés
#   JWT_SECRET      la même clé que l'API (obligatoire seulement pour les tests HTTP S3)
#   SORTIE          défaut ./analyse-sortie/wassim (dossier hors docs/, à ne pas commiter)

set -euo pipefail

# Versions fixées
REF=v0-baseline
GITLEAKS_VERSION=8.30.1
TRIVY_VERSION=0.77.0
DATE_MESURE=2026-12-07   # date de la mesure v0 (base Trivy du 07/12/2026)
PROJETS="domiaffaire-api-v0 domiaffaire-web-v0"
DOCS="$PWD/docs/mesures/v0"

SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
API_URL="${API_URL:-http://localhost:8080}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/wassim}"
TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL"' EXIT
mkdir -p "$SORTIE"/{securite,s3} "$TRAVAIL/v0"
export PYTHONIOENCODING=utf-8

PY=""
for c in python3 python; do
  if "$c" -c 'import sys; sys.exit(sys.version_info < (3, 8))' 2>/dev/null; then PY=$c; break; fi
done
[ -n "$PY" ] || { echo "Python 3.8 ou plus attendu"; exit 1; }

echo "== Vérifications"
g=$(gitleaks version); echo "Gitleaks $g" | tee "$SORTIE/versions.txt"
[ "${g#v}" = "$GITLEAKS_VERSION" ] || { echo "Gitleaks $GITLEAKS_VERSION attendu, trouvé $g"; exit 1; }
t=$(trivy --version | awk '/^Version:/ {print $2}'); echo "Trivy $t" | tee -a "$SORTIE/versions.txt"
[ "$t" = "$TRIVY_VERSION" ] || { echo "Trivy $TRIVY_VERSION attendu, trouvé $t"; exit 1; }
echo "Node $(node --version), npm $(npm --version)" | tee -a "$SORTIE/versions.txt"
"$PY" --version 2>&1 | tee -a "$SORTIE/versions.txt"
git cat-file -e "$REF^{commit}" || { echo "Tag $REF absent : git fetch --tags"; exit 1; }
[ -f .gitleaks.toml ] || { echo ".gitleaks.toml absent à la racine du dépôt"; exit 1; }

echo "== Code de $REF (git archive, sans toucher au dépôt)"
git archive "$REF" | tar -x -C "$TRAVAIL/v0"

echo "== S3 : Gitleaks (règles par défaut + règle code-acces-en-dur), historique jusqu'à $REF"
gitleaks detect --no-banner --source . --log-opts="$REF" --config .gitleaks.toml --redact \
  --report-format json --report-path "$SORTIE/securite/gitleaks-v0.json" || true   # code 1 = secret trouvé

echo "== S3 : issues CWE-798 dans SonarQube"
CWE_OK=sauté
if [ -n "${SONAR_TOKEN:-}" ]; then
  mkdir -p "$SORTIE/securite/sonarqube"
  for p in $PROJETS; do
    court=${p#domiaffaire-}; court=${court%-v0}
    curl -fsS -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/issues/search?componentKeys=$p&cwe=798&ps=500" \
      > "$SORTIE/securite/sonarqube/$court-cwe798.json"
  done
  CWE_OK=fait
else
  echo "  SONAR_TOKEN absent : partie sautée"
fi

echo "== S3 : tests HTTP sur l'API v0 ($API_URL)"
S3_OK=sauté
code=$(curl -s -o /dev/null -w '%{http_code}' "$API_URL/api/auth/login" || true)
if [ "$code" != "000" ] && [ -n "${JWT_SECRET:-}" ]; then
  cp "$DOCS/securite-tests/s3/s3_tests_v0.py" "$SORTIE/s3/"
  API_URL="$API_URL" "$PY" "$SORTIE/s3/s3_tests_v0.py"   # écrit resultats-s3-v0.csv à côté de la copie
  S3_OK=fait
else
  echo "  API injoignable ou JWT_SECRET absent : partie sautée (lancer d'abord v0 : docker compose --env-file .env --env-file infra/env/v0.env up -d)"
fi

echo "== S4 : npm audit (client, d'après package-lock.json)"
( cd "$TRAVAIL/v0/web-client-07-06-2024" && npm audit --json --package-lock-only ) \
  > "$SORTIE/securite/npm-audit-v0.json" || true   # code 1 = vulnérabilités trouvées

echo "== S4 : Trivy (API, dépendances Maven)"
# Même méthode que la mesure v0 : compiler d'abord pour remplir le dépôt Maven local, puis Trivy hors ligne.
( cd "$TRAVAIL/v0/api" && bash ./mvnw -B -q -DskipTests compile ) > "$SORTIE/securite/mvnw-compile.txt" 2>&1
trivy fs --quiet --scanners vuln --offline-scan --format json \
  --output "$SORTIE/securite/trivy-api-v0.json" "$TRAVAIL/v0/api"

echo "== S4 : CVSS >= 9 dont le correctif existe depuis plus d'un mois (au $DATE_MESURE)"
# Recalculé sur les rapports officiels de docs/ (même base de vulnérabilités que la mesure) : seules les dates
# des correctifs sont relues en ligne (Maven Central, api.github.com, registre npm).
"$PY" scripts/s4_cvss9.py --trivy "$DOCS/securite/trivy-api-v0.json" --npm "$DOCS/securite/npm-audit-v0.json" \
  --date "$DATE_MESURE" --csv "$SORTIE/securite/s4-cvss9-v0.csv"

echo "== S4 : appels à bypassSecurityTrustHtml (client)"
( cd "$TRAVAIL/v0/web-client-07-06-2024" && grep -rn "bypassSecurityTrustHtml" src || true ) \
  > "$SORTIE/securite/bypass-v0.txt"
actifs=$(grep -vcE '^[^:]+:[0-9]+:[[:space:]]*//' "$SORTIE/securite/bypass-v0.txt" || true)
commentes=$(grep -cE '^[^:]+:[0-9]+:[[:space:]]*//' "$SORTIE/securite/bypass-v0.txt" || true)
echo "  actifs $actifs, en commentaire $commentes"

echo
echo "== Comparaison avec docs/mesures/v0"
ECARTS=0
verifier() {  # $1 = ce qu'on compare, puis la commande qui réussit si c'est égal
  local nom=$1; shift
  if "$@" >/dev/null 2>&1; then echo "  identique  $nom"; else echo "  DIFFÉRENT  $nom"; ECARTS=$((ECARTS + 1)); fi
}
meme_json() {  # $1 = nom du calcul, $2 et $3 = fichiers : même résultat du calcul sur les deux fichiers
  "$PY" - "$@" <<'EOF'
import json, sys
from collections import Counter
calcul, a, b = sys.argv[1:4]
def lire(f):
    d = json.load(open(f, encoding="utf-8"))
    if calcul == "gitleaks":
        return sorted((x["RuleID"], x["File"], x["StartLine"]) for x in d)
    if calcul == "npm":
        return d["metadata"]["vulnerabilities"]
    if calcul == "trivy":
        return Counter(v["Severity"] for r in d.get("Results", []) for v in r.get("Vulnerabilities") or [])
    if calcul == "total":
        return d["total"]
sys.exit(lire(a) != lire(b))
EOF
}
verifier "S3 secrets Gitleaks (securite/gitleaks-v0.json)" \
  meme_json gitleaks "$SORTIE/securite/gitleaks-v0.json" "$DOCS/securite/gitleaks-v0.json"
if [ "$CWE_OK" = fait ]; then
  for c in api web; do
    verifier "S3 CWE-798 SonarQube $c (securite/sonarqube/$c-cwe798.json)" \
      meme_json total "$SORTIE/securite/sonarqube/$c-cwe798.json" "$DOCS/securite/sonarqube/$c-cwe798.json"
  done
fi
if [ "$S3_OK" = fait ]; then
  verifier "S3 tests HTTP (securite-tests/s3/resultats-s3-v0.csv)" \
    diff -q --strip-trailing-cr "$SORTIE/s3/resultats-s3-v0.csv" "$DOCS/securite-tests/s3/resultats-s3-v0.csv"
fi
verifier "S4 npm audit, nombre par niveau (securite/npm-audit-v0.json)" \
  meme_json npm "$SORTIE/securite/npm-audit-v0.json" "$DOCS/securite/npm-audit-v0.json"
verifier "S4 Trivy, nombre par niveau (securite/trivy-api-v0.json)" \
  meme_json trivy "$SORTIE/securite/trivy-api-v0.json" "$DOCS/securite/trivy-api-v0.json"
verifier "S4 CVSS >= 9 avec correctif depuis plus d'un mois : 22 (securite/s4-cvss9-v0.csv)" \
  diff -q --strip-trailing-cr "$SORTIE/securite/s4-cvss9-v0.csv" "$DOCS/securite/s4-cvss9-v0.csv"
verifier "S4 bypassSecurityTrustHtml (2 actifs, 6 en commentaire)" test "$actifs-$commentes" = "2-6"
echo "  (sautés : CWE-798 $CWE_OK, tests HTTP S3 $S3_OK)"
echo "  Note : npm audit et Trivy dépendent de la base de vulnérabilités du jour ; un écart sur ces deux lignes"
echo "  peut venir de nouvelles alertes publiées depuis la mesure, pas d'un changement du code."

echo
if [ "$ECARTS" -eq 0 ]; then
  echo "== Terminé : tous les chiffres sont les mêmes que dans docs/mesures/v0. Sorties dans $SORTIE"
else
  echo "== Terminé avec $ECARTS différence(s). Sorties dans $SORTIE"
  exit 1
fi
