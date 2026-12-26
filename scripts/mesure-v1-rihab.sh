#!/usr/bin/env bash
# Re-mesure v1 de la partie de Rihab (phase Control, §5.2) : M1 (S1200, S104, DIT), M2 (duplications) et famille
# orientée objet (CK), avec les mêmes outils et réglages que v0.
#
#   docker run -d --name sonar-rihab -p 127.0.0.1:9010:9000 -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true \
#     sonarqube:26.10.0.133078-community
#   SONAR_HOST_URL=http://localhost:9010 bash scripts/mesure-v1-rihab.sh
#
# Il faut un serveur SonarQube neuf (sinon donner SONAR_TOKEN), Java 17 ou plus, Docker, git, curl et Python 3.
#
# Pour chaque partie (API et client, en parallèle), v0-baseline est analysée d'abord, puis REF dans le même projet :
#   - les valeurs v0 relues doivent être celles de docs/mesures/v0/sonarqube (contrôle de la méthode) ;
#   - le « nouveau code » est ce qui a changé depuis v0 : c'est la valeur demandée par le contrat pour M2 (≤ 3 %).
# Les exports et CK sont ensuite faits par scripts/analyse-rihab.sh, le script de v0, sans changement.
#
# Variables : REF (défaut v1-final), SORTIE (défaut ./analyse-sortie/rihab-v1, hors de docs/).
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
export SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}" PYTHONIOENCODING=utf-8
export REF="${REF:-v1-final}" MESURE_VERSION=v1 SORTIE="${SORTIE:-$PWD/analyse-sortie/rihab-v1}"
eval "$(grep -E '^(SONAR_MAVEN_PLUGIN|SCANNER_IMAGE)=' scripts/preparer-sonarqube.sh)"
PY=python3; "$PY" -c '' 2>/dev/null || PY=python
COMMIT="$(git rev-parse -q --verify "$REF^{commit}")" || { echo "$REF introuvable (git fetch --tags)"; exit 1; }
TRAVAIL="$(mktemp -d)"; trap 'rm -rf "$TRAVAIL" 2>/dev/null || true' EXIT
mkdir -p "$SORTIE"
[ -n "${SONAR_TOKEN:-}" ] || SONAR_TOKEN="$(SANS_V0=1 bash scripts/preparer-sonarqube.sh)"
export SONAR_TOKEN
api() { curl -fsS -m 60 -u "$SONAR_TOKEN:" "$@"; }
champ() { "$PY" -c 'import json,sys
d=json.load(sys.stdin)
for c in sys.argv[1].split("."): d=d[int(c)] if c.isdigit() else d[c]
print(d)' "$1" | tr -d '\r'; }

DATE_V0="$(date -u -d "@$(git show -s --format=%ct 'v0-baseline^{commit}')" +%Y-%m-%dT%H:%M:%S+0000)"
for v in v0 v1; do
  mkdir -p "$TRAVAIL/$v"
  [ "$v" = v0 ] && r=v0-baseline || r="$COMMIT"
  git archive "$r" api web-client-07-06-2024 | tar -x -C "$TRAVAIL/$v"
done

analyser() {  # $1 = api|web, $2 = v0|v1, puis options ; attend la fin du traitement
  local partie=$1 v=$2 cle="domiaffaire-$1-v1" rapport="$TRAVAIL/tache-$1-$2.txt" cid id st; shift 2
  local opts=(-Dsonar.token="$SONAR_TOKEN" -Dsonar.projectKey="$cle" -Dsonar.scm.disabled=true "$@")
  if [ "$partie" = api ]; then
    ( cd "$TRAVAIL/$v/api" && bash ./mvnw -B -ntp -DskipTests compile "$SONAR_MAVEN_PLUGIN:sonar" \
        -Dsonar.host.url="$SONAR_HOST_URL" "${opts[@]}" )
    cp "$TRAVAIL/$v/api/target/sonar/report-task.txt" "$rapport"
  else
    cid="$(MSYS_NO_PATHCONV=1 docker create --user root --entrypoint sonar-scanner -w /usr/src \
      --add-host host.docker.internal:host-gateway "$SCANNER_IMAGE" \
      -Dsonar.host.url="${SONAR_HOST_URL/localhost/host.docker.internal}" -Dsonar.sources=src \
      -Dsonar.scanner.metadataFilePath=/tmp/report-task.txt "${opts[@]}")"
    ( cd "$TRAVAIL/$v/web-client-07-06-2024" && MSYS_NO_PATHCONV=1 docker cp . "$cid:/usr/src/" ) > /dev/null
    docker start -a "$cid" || { docker rm -f "$cid" > /dev/null; return 1; }
    ( cd "$TRAVAIL" && MSYS_NO_PATHCONV=1 docker cp "$cid:/tmp/report-task.txt" "$(basename "$rapport")" ) > /dev/null
    docker rm -f "$cid" > /dev/null
  fi
  id="$(grep '^ceTaskId=' "$rapport" | cut -d= -f2 | tr -d '\r')"
  for _ in $(seq 1 120); do
    st="$(api "$SONAR_HOST_URL/api/ce/task?id=$id" | champ task.status)"
    case "$st" in SUCCESS) return 0 ;; FAILED|CANCELED) echo "Analyse $id : $st"; return 1 ;; esac
    sleep 3
  done
  echo "Analyse $id non traitée"; return 1
}
mesures() { api "$SONAR_HOST_URL/api/measures/component?component=domiaffaire-$1-v1&metricKeys=$2"; }
partie() {
  local p=$1 a
  analyser "$p" v0 -Dsonar.projectDate="$DATE_V0"
  mesures "$p" duplicated_lines_density,duplicated_lines,lines > "$SORTIE/controle-v0-$p.json"
  a="$(api "$SONAR_HOST_URL/api/project_analyses/search?project=domiaffaire-$p-v1&ps=1" | champ analyses.0.key)"
  api -X POST "$SONAR_HOST_URL/api/new_code_periods/set" --data-urlencode "project=domiaffaire-$p-v1" \
    --data-urlencode branch=main --data-urlencode type=SPECIFIC_ANALYSIS --data-urlencode "value=$a" > /dev/null
  analyser "$p" v1
  mesures "$p" new_lines,new_duplicated_lines,new_duplicated_lines_density > "$SORTIE/m2-nouveau-code-$p-v1.json"
}
echo "== Analyses SonarQube de v0-baseline puis de $REF ($COMMIT), API et client en parallèle"
partie api > "$SORTIE/analyse-api.log" 2>&1 & P1=$!
partie web > "$SORTIE/analyse-web.log" 2>&1 & P2=$!
wait "$P1" || { tail -20 "$SORTIE/analyse-api.log"; exit 1; }
wait "$P2" || { tail -20 "$SORTIE/analyse-web.log"; exit 1; }

"$PY" - "$SORTIE" <<'PYTHON'
import json, sys
from pathlib import Path
def lire(f): return {m["metric"]: m.get("value", m.get("period", {}).get("value"))
                     for m in json.loads(Path(f).read_text(encoding="utf-8"))["component"]["measures"]}
s = Path(sys.argv[1]); ecart = False
for p in ("api", "web"):
    ref, vu = lire(f"docs/mesures/v0/sonarqube/m2-duplications-{p}-v0.json"), lire(s / f"controle-v0-{p}.json")
    ok = all(ref[k] == v for k, v in vu.items()); ecart |= not ok
    print(f"Contrôle v0 {p} : {vu} -> {'identique à docs/mesures/v0' if ok else 'DIFFÉRENT'}")
    print(f"Nouveau code {p} (depuis v0-baseline) : {lire(s / f'm2-nouveau-code-{p}-v1.json')}")
sys.exit(1 if ecart else 0)
PYTHON
echo "$COMMIT" > "$SORTIE/commit.txt"
bash scripts/analyse-rihab.sh
