#!/usr/bin/env bash
# =============================================================================
# analyse-firas.sh : mesures M3 (Analysabilité), M4 (Modifiabilité) et famille
# web (Lighthouse, axe) de DomiAffaire. Auteur : Firas Chabouh.
#
# Le script refait les mesures de docs/mesures/v0/web/ avec les mêmes outils et
# les mêmes versions, puis compare chaque résultat avec ce dossier et écrit
# « identique » ou « DIFFÉRENT » (code de sortie 1 s'il y a une différence).
# Il ne modifie jamais le code mesuré et n'écrit rien dans docs/ : le code est
# pris au tag par `git archive`, les sorties vont dans $SORTIE (hors docs/).
#
# Parties, chacune sautée proprement si ce qu'il lui faut manque :
#   1. SonarQube M3/M4 : lit les projets domiaffaire-api-v0 / domiaffaire-web-v0
#      (il faut SONAR_TOKEN et des projets déjà analysés, par ex. par
#      scripts/analyse-rihab.sh). Ce script ne lance pas d'analyse.
#   2. ESLint no-console / no-explicit-any (outils/eslint-mesure, versions fixées).
#   3. `grep any` : commande du contrat.
#   4. Lighthouse + axe sur 5 pages (outils/lighthouse-mesure), v0 lancée (API + client) :
#      avec Chrome + Node 22.19 sur le poste, sinon dans un conteneur (Dockerfile du même dossier).
#
# Variables (aucun secret n'est écrit dans un fichier) :
#   SONAR_TOKEN       jeton SonarQube en lecture ; sans lui, la partie 1 est sautée
#   SONAR_HOST_URL    défaut http://localhost:9000
#   CHROME_PATH       Chrome du poste ; sans lui, la partie 4 passe en conteneur
#   LH_EMAIL, LH_PASSWORD  compte client de test ; en conteneur, sans eux, un compte jetable est créé
#   LH_RESEAU         réseau du compose pour le conteneur, défaut domiaffaire_default
#   LH_BASE_URL       défaut http://localhost:4200   LH_API_URL  défaut http://localhost:8080/
#   SORTIE            défaut ./analyse-sortie/firas (hors docs/, à ne pas commiter)
#
# Usage, depuis la racine du dépôt :  bash scripts/analyse-firas.sh
# =============================================================================
set -euo pipefail
# Racine du dépôt. Lancé par scripts/lancer-analyses.sh, $0 vaut /dev/fd/NN : on ne peut pas partir de $0.
cd "$(git rev-parse --show-toplevel 2>/dev/null || echo "$(dirname "$0")/..")"

# --- Versions et références fixées --------------------------------------------
REF=v0-baseline
SONAR_VERSION_ATTENDUE=26.10.0.133078
NODE_WEB_MIN=22.19                    # Lighthouse 13.7.0 demande Node >= 22.19
DOCS="$PWD/docs/mesures/v0/web"
PAGES="accueil:/ inscription:/register domiciliation:/client/domiciliation-request blog:/client/all-blogs espace-client:/client/profile"

SONAR_HOST_URL="${SONAR_HOST_URL:-http://localhost:9000}"
export LH_BASE_URL="${LH_BASE_URL:-http://localhost:4200}"
export LH_API_URL="${LH_API_URL:-http://localhost:8080/}"
SORTIE="${SORTIE:-$PWD/analyse-sortie/firas}"
TRAVAIL="$(mktemp -d)"
trap 'rm -rf "$TRAVAIL"' EXIT
mkdir -p "$SORTIE"
# Sous Git Bash (Windows), Node ne comprend pas les chemins « /c/... » : on passe en « C:/... ».
if command -v cygpath >/dev/null 2>&1; then
  SORTIE="$(cygpath -m "$SORTIE")"; DOCS="$(cygpath -m "$DOCS")"; TRAVAIL="$(cygpath -m "$TRAVAIL")"
fi
# On efface seulement ce que ce script produit, jamais le reste de $SORTIE.
rm -rf "$SORTIE"/{sonarqube,lighthouse,axe} "$SORTIE"/{eslint-v0.json,grep-any-v0.txt,versions.txt}
mkdir -p "$SORTIE"/{sonarqube,lighthouse,axe} "$TRAVAIL/v0"

command -v node >/dev/null || { echo "Node attendu dans le PATH"; exit 1; }
git cat-file -e "$REF^{commit}" || { echo "Tag $REF absent : git fetch --tags"; exit 1; }
echo "Node $(node --version), npm $(npm --version)" | tee "$SORTIE/versions.txt"

echo "== Code du client de $REF (git archive, sans toucher au dépôt)"
git archive "$REF" web-client-07-06-2024/src | tar -x -C "$TRAVAIL/v0"
CLIENT="$TRAVAIL/v0/web-client-07-06-2024"

# --- 1. SonarQube M3/M4 -------------------------------------------------------
echo "== 1. SonarQube M3/M4"
SONAR_OK=sauté
q() { curl -fsS -m 60 -u "$SONAR_TOKEN:" "$SONAR_HOST_URL/api/$1"; }
if [ -z "${SONAR_TOKEN:-}" ]; then
  echo "  SONAR_TOKEN absent : partie sautée"
elif ! v=$(curl -fsS -m 10 "$SONAR_HOST_URL/api/system/status" | grep -o '"version":"[^"]*"' | cut -d'"' -f4); then
  echo "  SonarQube injoignable sur $SONAR_HOST_URL : partie sautée"
elif [ "$v" != "$SONAR_VERSION_ATTENDUE" ]; then
  echo "  SonarQube $SONAR_VERSION_ATTENDUE attendu, trouvé $v : partie sautée"
elif ! q "authentication/validate" 2>/dev/null | grep -q '"valid":true'; then
  echo "  SONAR_TOKEN refusé par SonarQube (jeton révoqué ou faux) : partie sautée"
elif ! q "components/show?component=domiaffaire-api-v0" >/dev/null 2>&1 \
  || ! q "components/show?component=domiaffaire-web-v0" >/dev/null 2>&1; then
  echo "  Projets domiaffaire-api-v0 / domiaffaire-web-v0 absents (pas encore analysés) : partie sautée"
else
  echo "SonarQube $v" | tee -a "$SORTIE/versions.txt"
  q "issues/search?componentKeys=domiaffaire-api-v0&rules=java:S106,java:S4507&ps=500" > "$SORTIE/sonarqube/m3-api-s106-s4507.json"
  for p in api web; do
    lang=java; [ "$p" = web ] && lang=typescript
    for r in S3776 S1541; do
      q "issues/search?componentKeys=domiaffaire-$p-v0&rules=$lang:$r&ps=500" > "$SORTIE/sonarqube/m3-$p-$(echo $r | tr 'S' 's').json"
    done
    q "measures/component?component=domiaffaire-$p-v0&metricKeys=sqale_debt_ratio,sqale_index,sqale_rating,ncloc" > "$SORTIE/sonarqube/m4-$p.json"
  done
  SONAR_OK=fait
fi

# --- 2. ESLint ----------------------------------------------------------------
echo "== 2. ESLint (no-console, no-explicit-any)"
mkdir -p "$TRAVAIL/eslint"
cp outils/eslint-mesure/package.json outils/eslint-mesure/package-lock.json outils/eslint-mesure/.eslintrc.json "$TRAVAIL/eslint/"
( cd "$TRAVAIL/eslint" && npm ci --silent --no-audit --no-fund )
E="$TRAVAIL/eslint/node_modules/.bin/eslint"
echo "ESLint $("$E" --version)" | tee -a "$SORTIE/versions.txt"
"$E" --no-eslintrc -c "$TRAVAIL/eslint/.eslintrc.json" --resolve-plugins-relative-to "$TRAVAIL/eslint" \
  -f json "$CLIENT/src/**/*.ts" > "$SORTIE/eslint-v0.json" || true   # code 1 = problèmes trouvés

# --- 3. grep any (commande du contrat) ---------------------------------------
echo "== 3. grep any"
( cd "$CLIENT" && grep -rEo ':\s*any\b|<any>|as any|any\[\]' --include=*.ts src | wc -l | tr -d ' ' ) > "$SORTIE/grep-any-v0.txt"
echo "  $(cat "$SORTIE/grep-any-v0.txt")"

# --- 4. Lighthouse + axe ------------------------------------------------------
# Deux façons, mêmes outils (outils/lighthouse-mesure, versions du package-lock.json) :
#   - sur le poste : CHROME_PATH, Node 22.19 ou plus, LH_EMAIL / LH_PASSWORD, v0 lancée sur :4200 / :8080 ;
#   - sinon dans un conteneur (outils/lighthouse-mesure/Dockerfile : Node 22.19.0 et le Chrome de
#     puppeteer-core 26.0.0), branché sur le réseau du compose de v0 (lancée avant par
#     `docker compose --env-file .env --env-file infra/env/v0.env up -d`). Sans
#     LH_EMAIL / LH_PASSWORD, il crée un compte client jetable. C'est le cas du service `analyse`.
echo "== 4. Lighthouse + axe (5 pages)"
WEB_OK=sauté
RESEAU="${LH_RESEAU:-domiaffaire_default}"     # réseau du compose (projet « domiaffaire »)
node_assez_recent() { node -e "const [a,b]=process.versions.node.split('.').map(Number);const [x,y]='$NODE_WEB_MIN'.split('.').map(Number);process.exit(a>x||(a===x&&b>=y)?0:1)"; }
if [ -n "${CHROME_PATH:-}" ] && [ -e "$CHROME_PATH" ] && [ -n "${LH_EMAIL:-}" ] && [ -n "${LH_PASSWORD:-}" ] && node_assez_recent; then
  if ! curl -fsS -m 10 -o /dev/null "$LH_BASE_URL/"; then
    echo "  Client v0 injoignable sur $LH_BASE_URL (lancer v0 d'abord) : partie sautée"
  else
    echo "  Mode : poste (Chrome $CHROME_PATH)"
    mkdir -p "$TRAVAIL/web"
    cp outils/lighthouse-mesure/package.json outils/lighthouse-mesure/package-lock.json outils/lighthouse-mesure/*.mjs "$TRAVAIL/web/"
    ( cd "$TRAVAIL/web" && npm ci --silent --no-audit --no-fund )
    # MSYS_NO_PATHCONV : sous Git Bash, les chemins « /client/... » ne doivent pas devenir des chemins Windows.
    # shellcheck disable=SC2086
    MSYS_NO_PATHCONV=1 node "$TRAVAIL/web/lh-connecte.mjs" "$SORTIE/lighthouse" $PAGES
    # shellcheck disable=SC2086
    MSYS_NO_PATHCONV=1 node "$TRAVAIL/web/axe-pages.mjs" "$SORTIE/axe" $PAGES
    WEB_OK=fait
  fi
elif ! command -v docker >/dev/null 2>&1 || ! docker info >/dev/null 2>&1; then
  echo "  Ni Chrome + Node $NODE_WEB_MIN (CHROME_PATH, LH_EMAIL, LH_PASSWORD) ni Docker : partie sautée"
elif ! docker network inspect "$RESEAU" >/dev/null 2>&1; then
  echo "  Réseau $RESEAU absent : lancer v0 d'abord (docker compose --env-file .env --env-file infra/env/v0.env up -d) : partie sautée"
else
  echo "  Mode : conteneur (outils/lighthouse-mesure/Dockerfile, réseau $RESEAU)"
  IMAGE=domiaffaire-mesure-web:v0
  NOM="mesure-web-$$"
  docker build -q -t "$IMAGE" outils/lighthouse-mesure >/dev/null
  # Pas de -v : depuis le service `analyse`, un chemin monté serait lu sur l'hôte. Sorties récupérées par docker cp.
  if MSYS_NO_PATHCONV=1 docker run --name "$NOM" --network "$RESEAU" -e PAGES="$PAGES"        -e LH_EMAIL="${LH_EMAIL:-}" -e LH_PASSWORD="${LH_PASSWORD:-}" "$IMAGE"; then
    MSYS_NO_PATHCONV=1 docker cp "$NOM:/sortie/lighthouse/." "$SORTIE/lighthouse/"
    MSYS_NO_PATHCONV=1 docker cp "$NOM:/sortie/axe/." "$SORTIE/axe/"
    MSYS_NO_PATHCONV=1 docker cp "$NOM:/sortie/versions-web.txt" "$TRAVAIL/versions-web.txt"
    cat "$TRAVAIL/versions-web.txt" | tee -a "$SORTIE/versions.txt"
    WEB_OK=fait
  else
    echo "  Mesure web en conteneur en échec"
    ECHEC_WEB=1
  fi
  docker rm -f "$NOM" >/dev/null 2>&1 || true
fi

# --- Comparaison avec docs/mesures/v0/web --------------------------------------
echo
echo "== Comparaison avec docs/mesures/v0/web"
ECARTS=0
[ -n "${ECHEC_WEB:-}" ] && { echo "  DIFFÉRENT  mesure web en conteneur en échec"; ECARTS=1; }
verifier() {  # $1 = ce qu'on compare, puis la commande qui réussit si c'est égal
  local nom=$1; shift
  if "$@" >/dev/null 2>&1; then echo "  identique  $nom"; else echo "  DIFFÉRENT  $nom"; ECARTS=$((ECARTS + 1)); fi
}
meme() {  # $1 = calcul, $2 = fichier mesuré, $3 = fichier de référence : même résultat du calcul
  node - "$@" <<'EOF'
const fs = require('fs');
const [calcul, a, b] = process.argv.slice(2);
const lire = (f) => {
  const t = fs.readFileSync(f, 'utf8');
  if (calcul === 'nombre') return t.trim();
  const d = JSON.parse(t);
  switch (calcul) {
    case 'total': return d.total;
    case 'dette': return d.component.measures
      .filter((m) => ['sqale_debt_ratio', 'sqale_rating'].includes(m.metric))
      .map((m) => `${m.metric}=${m.value}`).sort().join(' ');
    case 'eslint': {
      const c = {};
      d.forEach((f) => f.messages.forEach((m) => { c[m.ruleId] = (c[m.ruleId] || 0) + 1; }));
      return Object.keys(c).sort().map((k) => `${k}=${c[k]}`).join(' ');
    }
    case 'axe': return d.violations.map((v) => v.id).sort().join(' ');
  }
};
process.exit(lire(a) === lire(b) ? 0 : 1);
EOF
}

if [ "$SONAR_OK" = fait ]; then
  verifier "M3 S106 + S4507 API : 5 + 2 (sonarqube/m3-api-s106-s4507.json)" \
    meme total "$SORTIE/sonarqube/m3-api-s106-s4507.json" "$DOCS/sonarqube/m3-api-s106-s4507.json"
  for f in m3-api-s3776 m3-web-s3776 m3-api-s1541 m3-web-s1541; do
    verifier "M3 $f (sonarqube/$f.json)" meme total "$SORTIE/sonarqube/$f.json" "$DOCS/sonarqube/$f.json"
  done
  for p in api web; do
    verifier "M4 ratio de dette et note $p (sonarqube/m4-$p.json)" \
      meme dette "$SORTIE/sonarqube/m4-$p.json" "$DOCS/sonarqube/m4-$p.json"
  done
fi
verifier "M3/M4 ESLint : no-console 152, no-explicit-any 405 (eslint-v0.json)" \
  meme eslint "$SORTIE/eslint-v0.json" "$DOCS/eslint-v0.json"
verifier "M4 grep any : 405 (grep-any-v0.txt)" meme nombre "$SORTIE/grep-any-v0.txt" "$DOCS/grep-any-v0.txt"
if [ "$WEB_OK" = fait ]; then
  for p in $PAGES; do
    n=${p%%:*}
    verifier "Web axe $n : mêmes règles violées (axe/axe-$n.json)" \
      meme axe "$SORTIE/axe/axe-$n.json" "$DOCS/axe/axe-$n.json"
  done
  echo "  Lighthouse (information, non comparé : les scores varient d'un passage à l'autre)"
  for p in $PAGES; do
    n=${p%%:*}
    node -e "const s=f=>{const r=require(f).categories;return ['performance','accessibility','best-practices','seo'].map(k=>Math.round(r[k].score*100)).join('/')};console.log('    $n : v0 '+s('$DOCS/lighthouse/lh-$n.report.json')+' ; maintenant '+s('$SORTIE/lighthouse/lh-$n.report.json'))"
  done
fi
echo "  (sautés : SonarQube $SONAR_OK, Lighthouse + axe $WEB_OK)"

echo
if [ "$ECARTS" -eq 0 ]; then
  echo "== Terminé : tous les chiffres comparés sont les mêmes que dans docs/mesures/v0/web. Sorties dans $SORTIE"
else
  echo "== Terminé avec $ECARTS différence(s). Sorties dans $SORTIE"
  exit 1
fi
