#!/usr/bin/env bash
# Re-mesure v1 de Wassim (phase Control, §5.2) : S3 Authenticité et S4 Résistance, avec les mêmes outils, les mêmes
# versions et les mêmes règles de comptage que v0 (scripts/analyse-wassim.sh), puis tableau v0 -> v1 -> seuil.
# Les 4 indicateurs DORA sont calculés à part : scripts/dora.py.
#
#   bash scripts/mesure-v1-wassim.sh                         # mesure officielle : tag v1-final
#   REF=origin/develop bash scripts/mesure-v1-wassim.sh      # mesure d'un autre commit, avant le tag
#
# Lancé aussi par le workflow .github/workflows/mesure-v1.yml.
#
# Il faut : git, gitleaks 8.30.1, trivy 0.77.0, npm 10.8.2, Java 17, Docker (Testcontainers), Python 3, réseau.
# Différences voulues avec v0 :
#   - Gitleaks lit les fichiers du commit mesuré et les commits depuis v0-baseline (comme le pipeline) ; l'historique
#     complet, commande exacte de v0, est donné en plus : il contient toujours le code de v0, jamais modifié ;
#   - les 5 cas HTTP de S3 sont rejoués par S3AuthenticiteIT (JUnit + MockMvc, outil du contrat, action 28) ;
#   - la recherche CWE-798 dans SonarQube est lue dans les sorties de scripts/mesure-v1-ines.sh, qui analyse déjà le
#     même commit ; sans ces sorties, la ligne du tableau dit « non mesuré ».
#
# Variables (facultatives) :
#   REF           commit ou tag mesuré, défaut v1-final
#   VERSION       nom de la mesure, défaut v1
#   DATE_MESURE   défaut : aujourd'hui (UTC) ; sert à la règle « correctif depuis plus d'un mois »
#   SORTIE        défaut ./analyse-sortie/wassim-<VERSION> (hors docs/, à ne pas commiter)
#   SORTIE_INES   défaut ./analyse-sortie/ines-<VERSION>
#   GITHUB_TOKEN  lecture des alertes GitHub, limite d'appels plus haute
#   COPIER=1      copie les résultats dans docs/mesures/<VERSION>/

set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

GITLEAKS_VERSION=8.30.1
TRIVY_VERSION=0.77.0
NPM_VERSION=10.8.2
REF="${REF:-v1-final}"
VERSION="${VERSION:-v1}"
DATE_MESURE="${DATE_MESURE:-$(date -u +%F)}"
RACINE="$PWD"
SORTIE="${SORTIE:-$RACINE/analyse-sortie/wassim-$VERSION}"
SORTIE_INES="${SORTIE_INES:-$RACINE/analyse-sortie/ines-$VERSION}"
export PYTHONIOENCODING=utf-8
export JWT_SECRET="${JWT_SECRET:-$(head -c 48 /dev/urandom | base64 | tr -d '\n')}"

PY=""
for c in python3 python; do
  if "$c" -c 'import sys; sys.exit(sys.version_info < (3, 8))' 2>/dev/null; then PY=$c; break; fi
done
[ -n "$PY" ] || { echo "Python 3.8 ou plus attendu"; exit 1; }
COMMIT="$(git rev-parse -q --verify "$REF^{commit}")" \
  || { echo "$REF introuvable (tag v1-final pas encore posé ? git fetch --tags)"; exit 1; }

TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL" 2>/dev/null || true' EXIT
rm -rf "$SORTIE"/{securite,s3}; mkdir -p "$SORTIE"/{securite,s3} "$TRAVAIL/code"

echo "== Vérifications"
exiger() {  # $1 = outil, $2 = version attendue, $3 = version trouvée
  [ "$2" = "$3" ] || { echo "$1 $2 attendu (même version que v0), trouvé $3"; exit 1; }
}
exiger Gitleaks "$GITLEAKS_VERSION" "$(gitleaks version | tr -d 'v\r')"
exiger Trivy "$TRIVY_VERSION" "$(trivy --version | awk '/^Version:/ {print $2}' | tr -d '\r')"
exiger npm "$NPM_VERSION" "$(npm --version | tr -d '\r')"
java -version 2>&1 | grep -q '"17\.' || { echo "Java 17 attendu"; exit 1; }

echo "== Code de $REF (git archive, comme pour v0)"
git archive "$COMMIT" | tar -x -C "$TRAVAIL/code"
CLIENT="$TRAVAIL/code/web-client-07-06-2024"

echo "== S3 : Gitleaks (règles par défaut + règle code-acces-en-dur)"
gl() {  # code 1 = secret trouvé : c'est une mesure, pas une panne ; le rapport doit exister
  local rapport=$1; shift
  gitleaks "$@" --no-banner --config "$TRAVAIL/code/.gitleaks.toml" --redact --report-format json \
    --report-path "$rapport" || true
  [ -s "$rapport" ] || { echo "Gitleaks n'a pas écrit $rapport"; exit 1; }
}
( cd "$TRAVAIL/code" && gl "$SORTIE/securite/gitleaks-fichiers-$VERSION.json" dir . )
gl "$SORTIE/securite/gitleaks-commits-$VERSION.json" git . --log-opts="v0-baseline..$COMMIT"
gl "$SORTIE/securite/gitleaks-historique-$VERSION.json" git . --log-opts="$COMMIT"

echo "== S3 (tests) et S4 (Trivy, npm audit), en parallèle"
tests_s3() {
  ( cd "$TRAVAIL/code/api" && bash ./mvnw -B -ntp verify -DskipUTs=true -Dit.test=S3AuthenticiteIT \
      -Dmaven.test.failure.ignore=true ) > "$SORTIE/s3/mvnw-s3.txt" 2>&1 || true
  cp "$TRAVAIL/code/api/target/mesures/s3.csv" "$SORTIE/s3/s3-$VERSION.csv" \
    || { tail -40 "$SORTIE/s3/mvnw-s3.txt"; echo "S3AuthenticiteIT n'a pas écrit s3.csv"; return 1; }
}
audit_client() {
  # Délai court et nouvel essai : une connexion restée ouverte sans réponse bloquerait la mesure plusieurs minutes
  ( cd "$CLIENT" && npm audit --json --package-lock-only --fetch-timeout=60000 --fetch-retries=3 ) \
    > "$SORTIE/securite/npm-audit-$VERSION.json" || true
  # Un rapport sans « vulnerabilities » (registre injoignable) ne doit pas passer pour « 0 vulnérabilité »
  "$PY" -c 'import json,sys; sys.exit("vulnerabilities" not in json.load(open(sys.argv[1], encoding="utf-8")))' \
    "$SORTIE/securite/npm-audit-$VERSION.json" || { echo "npm audit n'a pas répondu"; return 1; }
}
base_trivy() {
  for _ in 1 2 3; do trivy fs --quiet --download-db-only && return 0; sleep 10; done
  echo "Base de vulnérabilités Trivy injoignable"; return 1
}
tests_s3 & P1=$!
audit_client & P2=$!
base_trivy & P3=$!
wait "$P1"; wait "$P2"; wait "$P3"
# Après les tests : ils ont compilé l'API et rempli le dépôt Maven local, que Trivy lit hors ligne (méthode de v0).
# Lancé depuis le code extrait : le rapport contient « api », pas le chemin du poste.
( cd "$TRAVAIL/code" && trivy fs --quiet --scanners vuln --offline-scan --skip-db-update --format json \
    --output "$SORTIE/securite/trivy-api-$VERSION.json" api )

{
  echo "Mesure $VERSION de Wassim : $REF = $COMMIT, le $DATE_MESURE"
  echo "Gitleaks $GITLEAKS_VERSION, Trivy $TRIVY_VERSION, npm $NPM_VERSION, Node $(node --version)"
  trivy --version | grep -E 'UpdatedAt' | sed 's/^ */Base Trivy : /' || true
  java -version 2>&1 | head -1
  "$PY" --version 2>&1
} | tr -d '\r' | tee "$SORTIE/versions.txt"

echo "== S4 : CVSS >= 9 dont le correctif existe depuis plus d'un mois (au $DATE_MESURE)"
code=0
"$PY" scripts/s4_cvss9.py --trivy "$SORTIE/securite/trivy-api-$VERSION.json" \
  --npm "$SORTIE/securite/npm-audit-$VERSION.json" --date "$DATE_MESURE" \
  --csv "$SORTIE/securite/s4-cvss9-$VERSION.csv" --bloquant || code=$?
[ "$code" != 2 ] || { echo "Date de correctif illisible : mesure impossible"; exit 1; }   # 1 = seuil dépassé, mesuré

echo "== S4 : délai de correction écrit pour chaque vulnérabilité restante"
# Les dates de première détection viennent du registre du commit mesuré.
cp "$TRAVAIL/code/docs/mesures/v1/securite/registre-vulnerabilites.csv" "$SORTIE/securite/" 2>/dev/null || true
"$PY" scripts/s4_registre.py --trivy "$SORTIE/securite/trivy-api-$VERSION.json" \
  --npm "$SORTIE/securite/npm-audit-$VERSION.json" --lock "$CLIENT/package-lock.json" --date "$DATE_MESURE" \
  --delais "$TRAVAIL/code/qualite/delais-correction.json" \
  --csv "$SORTIE/securite/registre-vulnerabilites.csv" | tee "$SORTIE/securite/registre.txt" || true

echo "== S3 : CWE-798 dans SonarQube (sorties de scripts/mesure-v1-ines.sh)"
for p in api web; do
  f="$SORTIE_INES/s1/sonar-cwe798-domiaffaire-$p-$VERSION.json"
  if [ -f "$f" ] && grep -q "$COMMIT" "$SORTIE_INES/versions.txt"; then
    cp "$f" "$SORTIE/securite/cwe798-$p-$VERSION.json"
  else
    echo "  $p : pas de sortie pour ce commit, ligne « non mesuré »"
  fi
done

echo "== Tableau v0 -> $VERSION"
"$PY" scripts/mesure_v1_resume_wassim.py --sortie "$SORTIE" --version "$VERSION" --ref "$REF" --commit "$COMMIT" \
  --date "$DATE_MESURE" | tee "$SORTIE/resume-wassim-$VERSION.md"
[ -n "${GITHUB_STEP_SUMMARY:-}" ] && cat "$SORTIE/resume-wassim-$VERSION.md" >> "$GITHUB_STEP_SUMMARY"

if [ "${COPIER:-0}" = "1" ]; then
  D="docs/mesures/$VERSION"
  mkdir -p "$D/securite" "$D/securite-tests/s3"
  cp "$SORTIE/securite/"*.json "$SORTIE/securite/"*.csv "$D/securite/"
  cp "$SORTIE/s3/s3-$VERSION.csv" "$D/securite-tests/s3/"
  cp "$SORTIE/resume-wassim-$VERSION.md" "$D/"
  cp "$SORTIE/versions.txt" "$D/versions-wassim.txt"
  echo "== Copié dans $D (à relire puis commiter dans une PR)"
fi
echo "== Terminé. Sorties dans $SORTIE"
