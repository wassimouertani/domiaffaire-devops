#!/usr/bin/env bash
# Analyse SonarQube du pipeline (actions 19 et 21 du plan d'action) pour une partie : api ou web.
#
#   bash scripts/ci-sonarqube.sh api <commit de base> [<commit qui date la base>]      (ou web)
#
# Pour une PR, le pipeline analyse le commit de fusion : base = develop (1er parent), et la base est datée du
# point de départ de la PR (merge-base) ; ainsi tout ce que la PR a écrit compte comme nouveau code.
#
# SonarQube 26.10.0.133078 doit tourner sur SONAR_HOST_URL (service du job GitHub Actions, ou
# docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube en local). Étapes :
#   1. préparation du serveur neuf : jeton, profil DomiAffaire (scripts/preparer-sonarqube.sh, SANS_V0=1) ;
#   2. Quality Gate DomiAffaire créé depuis qualite/quality-gate.json (décrit en code, versionné), avec les
#      conditions de la partie analysée (la couverture du nouveau code ne concerne que l'API, action 18) ;
#   3. analyse du commit de base (base de la PR, ou commit précédent sur develop/main), datée de ce commit ;
#   4. analyse du code de la PR : les conditions du Quality Gate portent sur ce qui a changé depuis la base,
#      et l'analyse attend le résultat du Quality Gate (sonar.qualitygate.wait) : rouge = échec du pipeline ;
#   5. rapport ISO 5055 (outil sonarqube-iso5055 + scripts/iso5055_compter.py) après chaque analyse, puis
#      contrôle : 0 nouvelle occurrence en Maintenabilité et en Sécurité (scripts/sonar_ci.py iso-ecart) ;
#   6. seuils du contrat portés par des règles (S1200, S104, S1541) et héritage (DIT) : actions 18 et 27.
# Sorties (rapports) : analyse-sortie/ci-<partie>/ (hors docs/, publiées en artefact par le pipeline).
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
PARTIE="${1:?api ou web}"
BASE="${2:?commit de base}"
REF_DATE="${3:-$BASE}"
case "$PARTIE" in api|web) ;; *) echo "Partie inconnue : $PARTIE (api ou web)"; exit 1;; esac

# Mêmes versions d'outils que les mesures v0 (une seule source : scripts/preparer-sonarqube.sh)
eval "$(grep -E '^(SONAR_MAVEN_PLUGIN|SCANNER_IMAGE)=' scripts/preparer-sonarqube.sh)"
ISO_DEPOT=https://github.com/inesCherif/sonarqube-iso5055
ISO_COMMIT=eeeb61f
export SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}" PYTHONIOENCODING=utf-8
KEY="domiaffaire-$PARTIE-ci"
SORTIE="$PWD/analyse-sortie/ci-$PARTIE"
TRAVAIL="$(mktemp -d)"
mkdir -p "$SORTIE"
# Le scanner du client tourne en root dans son conteneur : le nettoyage ne doit pas faire échouer le script.
trap 'git worktree remove --force "$TRAVAIL/base" 2>/dev/null || true; rm -rf "$TRAVAIL" 2>/dev/null || true' EXIT

echo "== 1. Préparation de SonarQube"
SONAR_TOKEN="$(SANS_V0=1 bash scripts/preparer-sonarqube.sh)"
export SONAR_TOKEN
[ -n "${GITHUB_ACTIONS:-}" ] && echo "::add-mask::$SONAR_TOKEN"

echo "== 2. Quality Gate (qualite/quality-gate.json)"
python3 scripts/sonar_ci.py porte qualite/quality-gate.json --partie "$PARTIE"

analyser() {  # $1 = dossier du code, $2 = version, $3 = date (vide = maintenant), $4 = options en plus
  local dossier="$1" version="$2" date="$3"; shift 3
  local opts=(-Dsonar.host.url="$SONAR_HOST_URL" -Dsonar.projectKey="$KEY" -Dsonar.projectName="DomiAffaire $PARTIE (CI)"
              -Dsonar.projectVersion="$version" -Dsonar.qualitygate.wait=true -Dsonar.qualitygate.timeout=600 "$@")
  [ -n "$date" ] && opts+=(-Dsonar.projectDate="$date")
  if [ "$PARTIE" = api ]; then
    ( cd "$dossier/api" && bash ./mvnw -B -ntp -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" "${opts[@]}" )
  else
    # node_modules d'abord : sans les types d'Angular, l'analyseur TypeScript ne voit pas les API dépréciées
    ( cd "$dossier/web-client-07-06-2024" && npm ci --legacy-peer-deps --ignore-scripts --no-audit --no-fund ) > /dev/null
    docker run --rm --user root --network host -e SONAR_TOKEN -v "$dossier:/usr/src" \
      -w /usr/src/web-client-07-06-2024 --entrypoint sonar-scanner "$SCANNER_IMAGE" -Dsonar.sources=src "${opts[@]}"
  fi
}

rapport_iso() {  # $1 = nom du rapport (base ou pr)
  "${PY:-python3}" "$TRAVAIL/iso/iso5055_report.py" --project "$KEY" --url "$SONAR_HOST_URL" --details \
    --json "$SORTIE/iso5055-$PARTIE-$1.json" > "$SORTIE/iso5055-$PARTIE-$1.txt"
  "${PY:-python3}" scripts/iso5055_compter.py --outil "$SORTIE/iso5055-$PARTIE-$1.json" \
    --cwes "$TRAVAIL/iso/iso5055-cwes.json" --url "$SONAR_HOST_URL" \
    --json "$SORTIE/iso5055-$PARTIE-$1-retenu.json" | tee "$SORTIE/iso5055-$PARTIE-$1-retenu.txt"
}

git clone -q "$ISO_DEPOT" "$TRAVAIL/iso" && git -C "$TRAVAIL/iso" checkout -q "$ISO_COMMIT"

echo "== 3. Analyse de la base ($BASE)"
git worktree add -q --detach "$TRAVAIL/base" "$BASE"
DATE_BASE="$(date -u -d "@$(git show -s --format=%ct "$REF_DATE")" +%Y-%m-%dT%H:%M:%S+0000)"
# Dossier de travail sans .git complet : pas de blame (inutile pour la base)
analyser "$TRAVAIL/base" "base-$(git rev-parse --short "$BASE")" "$DATE_BASE" -Dsonar.scm.disabled=true
rapport_iso base

echo "== 4. Analyse du code de la PR ($(git rev-parse --short HEAD)), Quality Gate bloquant"
OPTS_PR=()
JACOCO=api/target/site/jacoco-total/jacoco.xml
[ "$PARTIE" = api ] && [ -f "$JACOCO" ] && OPTS_PR+=(-Dsonar.coverage.jacoco.xmlReportPaths="$PWD/$JACOCO")
# Un échec d'analyse autre que le Quality Gate (compilation, réseau) arrête tout de suite le pipeline.
analyser "$PWD" "pr-$(git rev-parse --short HEAD)" "" "${OPTS_PR[@]}" 2>&1 | tee "$SORTIE/analyse-$PARTIE-pr.log" \
  || grep -q "QUALITY GATE STATUS: FAILED" "$SORTIE/analyse-$PARTIE-pr.log" || { echo "Analyse en échec (hors Quality Gate)"; exit 1; }
echo "== Revues de sécurité écrites dans le dépôt (qualite/revues-securite.json)"
python3 scripts/sonar_ci.py revues qualite/revues-securite.json --projet "$KEY"
# Verdict final lu après les revues : SonarQube recalcule le Quality Gate quand une alerte est acceptée.
echo "== Quality Gate après les revues"
sleep 5
QG=0
python3 scripts/sonar_ci.py statut --projet "$KEY" | tee "$SORTIE/quality-gate-$PARTIE.txt" || QG=$?
rapport_iso pr

echo "== 5. ISO 5055 : nouvelles occurrences (base -> PR)"
ISO=0
python3 scripts/sonar_ci.py iso-ecart "$SORTIE/iso5055-$PARTIE-base-retenu.json" "$SORTIE/iso5055-$PARTIE-pr-retenu.json" \
  | tee "$SORTIE/iso5055-$PARTIE-ecart.txt" || ISO=$?

echo "== 6. Seuils du contrat portés par des règles et héritage (actions 18 et 27)"
REGLES=0
python3 scripts/sonar_ci.py regles qualite/quality-gate.json --projet "$KEY" --partie "$PARTIE" \
  | tee "$SORTIE/regles-$PARTIE.txt" || REGLES=$?
if [ "$PARTIE" = api ]; then
  MAX_DIT="$(python3 -c 'import json; print(json.load(open("qualite/quality-gate.json"))["heritage"]["max"])')"
  python3 scripts/heritage.py api/src/main/java --max "$MAX_DIT" | tee -a "$SORTIE/regles-$PARTIE.txt" || REGLES=$?
fi

if [ -n "${GITHUB_STEP_SUMMARY:-}" ]; then
  {
    echo "## SonarQube ($PARTIE) : Quality Gate $([ "$QG" -eq 0 ] && echo "vert" || echo "**ROUGE**")"
    echo '```'; cat "$SORTIE/quality-gate-$PARTIE.txt"; echo; cat "$SORTIE/iso5055-$PARTIE-ecart.txt"
    echo; cat "$SORTIE/regles-$PARTIE.txt"; echo '```'
  } >> "$GITHUB_STEP_SUMMARY"
fi
[ "$QG" -eq 0 ] || { echo "Quality Gate DomiAffaire rouge : pipeline en échec (actions 18 et 21)"; exit 1; }
[ "$ISO" -eq 0 ] || exit 1
[ "$REGLES" -eq 0 ] || { echo "Seuil du contrat dépassé (règle ou héritage) : pipeline en échec (actions 18 et 27)"; exit 1; }
echo "Quality Gate vert, 0 nouvelle occurrence ISO 5055 et seuils du contrat respectés"
