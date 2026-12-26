#!/usr/bin/env bash
# Approvisionnement des environnements de DomiAffaire (action 26, Infrastructure as Code, énoncé §4.6).
# Un tiers reconstruit chaque environnement avec une seule commande, depuis un clone du dépôt (Git Bash ou Linux) :
#
#   bash infra/provisionner.sh actuelle            version actuelle, construite depuis le code du dépôt
#   bash infra/provisionner.sh v0                  version de départ (tag v0-baseline), environnement de mesure
#   bash infra/provisionner.sh staging [version]   staging : images publiées (avec version) ou construites ici (sans)
#   bash infra/provisionner.sh mesure              v0 + SonarQube + toutes les mesures v0 (clone normal seulement)
#   bash infra/provisionner.sh <environnement> --arret     arrête l'environnement, sans rien supprimer
#
# Ce que fait le script, dans l'ordre :
#   1. vérifie les outils (bash, git, curl, Docker qui répond, Docker Compose >= 2.17) ;
#   2. vérifie les ports (8080 et 4200 ; 9000 pour « mesure ») : libres, ou déjà tenus par ce même environnement ;
#   3. crée .env depuis .env.example s'il manque (JWT_SECRET et ACCOUNTANT_SIGNUP_CODE tirés au hasard) ;
#   4. lance l'environnement avec les fichiers et scripts du dépôt (compose.yaml, infra/env/v0.env,
#      compose.staging.yaml, scripts/construire-images.sh, scripts/deploy.sh, service « analyse ») ;
#   5. finit par un contrôle (smoke test, ou routes de v0, ou comparaison des mesures).
#
# Garanties : un .env existant n'est jamais modifié ; aucun secret n'est affiché ; aucun volume n'est supprimé
# (pas de « down -v », pas de « prune ») ; aucun conteneur d'un autre environnement n'est arrêté ; on peut relancer
# la même commande sans risque : au second passage, api et web peuvent être recréés (l'attestation de provenance
# ajoutée par BuildKit change à chaque build), MongoDB et les données sont gardés. Aucune commande Git qui écrit.
# Codes de sortie : 0 réussi ; 1 échec (message « ÉCHEC : ... » avec la marche à suivre) ; 2 mauvais usage.
#
# Sources des réglages repris :
#   - Compose >= 2.17 : « additional_contexts » (https://github.com/docker/compose/releases/tag/v2.17.0) et
#     plusieurs --env-file (https://github.com/docker/compose/releases/tag/v2.17.0-rc.1) ; ordre des fichiers :
#     https://docs.docker.com/compose/how-tos/environment-variables/variable-interpolation/
#   - port libre = curl code 7, CURLE_COULDNT_CONNECT (https://curl.se/libcurl/c/libcurl-errors.html), même test
#     que scripts/deploy.sh ;
#   - règles du mot de passe des comptes locaux SonarQube (12 caractères, majuscule, minuscule, chiffre, caractère
#     spécial) : réponse de SonarSource sur leur forum, aucune page de documentation trouvée
#     (https://community.sonarsource.com/t/how-can-i-configure-the-password-policy-rule-for-local-accounts-in-sonarqube-10-7/135784).
set -uo pipefail

echec() { echo "ÉCHEC : $*" >&2; exit 1; }
etape() { echo "== $*"; }
ok() { echo "ok     : $*"; }

usage() {
  sed -n '5,9p' "$0" | sed 's/^# \{0,1\}//' >&2
  exit 2
}

# ---------- arguments ----------
ENV_DEMANDE="${1:-}"
[ -n "$ENV_DEMANDE" ] || usage
shift
ARRET=non
VERSION=""
for arg in "$@"; do
  case "$arg" in
    --arret) ARRET=oui ;;
    -*) echo "option inconnue : $arg" >&2; usage ;;
    *)
      [ "$ENV_DEMANDE" = staging ] && [ -z "$VERSION" ] || { echo "argument en trop : $arg" >&2; usage; }
      VERSION="$arg" ;;
  esac
done

RACINE="$(cd "$(dirname "$0")/.." && pwd)" || echec "dossier du dépôt introuvable"
cd "$RACINE" || echec "dossier du dépôt introuvable"

# Projet compose, commande compose et ports de chaque environnement (noms de l'action 15).
case "$ENV_DEMANDE" in
  actuelle) PROJET=domiaffaire-app;     COMPOSE=(docker compose);                                             PORTS="8080 4200" ;;
  v0)       PROJET=domiaffaire;         COMPOSE=(docker compose --env-file .env --env-file infra/env/v0.env); PORTS="8080 4200" ;;
  mesure)   PROJET=domiaffaire;         COMPOSE=(docker compose --env-file .env --env-file infra/env/v0.env); PORTS="8080 4200 9000" ;;
  staging)  PROJET=domiaffaire-staging; COMPOSE=(docker compose -f compose.staging.yaml);                     PORTS="8080 4200" ;;
  *) echo "environnement inconnu : « $ENV_DEMANDE »" >&2; usage ;;
esac

# ---------- 1. outils ----------
verifier_outils() {
  etape "Outils"
  [ "${BASH_VERSINFO[0]:-0}" -ge 4 ] || echec "bash 4 ou plus est nécessaire (version trouvée : $BASH_VERSION)"
  local outil
  for outil in git curl docker; do
    command -v "$outil" > /dev/null || echec "$outil est introuvable : l'installer (voir infra/README.md, « Prérequis »)"
  done
  docker info > /dev/null 2>&1 \
    || echec "Docker ne répond pas : lancer Docker Desktop (Windows) ou le service docker (Linux), puis relancer"
  local version majeure mineure
  version="$(docker compose version --short 2> /dev/null)" \
    || echec "Docker Compose v2 est introuvable (« docker compose version » échoue)"
  version="${version#v}"
  majeure="${version%%.*}"
  mineure="${version#*.}"; mineure="${mineure%%.*}"
  [[ "$majeure" =~ ^[0-9]+$ && "$mineure" =~ ^[0-9]+$ ]] || echec "version de Docker Compose illisible : « $version »"
  if [ "$majeure" -lt 2 ] || { [ "$majeure" -eq 2 ] && [ "$mineure" -lt 17 ]; }; then
    echec "Docker Compose $version trop ancien : 2.17 ou plus est nécessaire (mettre Docker Desktop à jour)"
  fi
  git rev-parse --show-toplevel > /dev/null 2>&1 \
    || echec "ce dossier n'est pas un dépôt Git : partir d'un clone (git clone ..., voir infra/README.md)"
  ok "bash $BASH_VERSION, Docker qui répond, Docker Compose $version, git, curl"
}

# ---------- 2. ports ----------
# service_du_port <port> : service compose qui publie ce port dans nos fichiers compose.
service_du_port() {
  case "$1" in 8080) echo api ;; 4200) echo web ;; 9000) echo sonarqube ;; esac
}

# commande_arret <projet> : commande qui arrête l'environnement de ce projet compose.
commande_arret() {
  case "$1" in
    domiaffaire-app) echo "bash infra/provisionner.sh actuelle --arret" ;;
    domiaffaire) echo "bash infra/provisionner.sh mesure --arret   (v0 et SonarQube de mesure)" ;;
    domiaffaire-staging) echo "bash infra/provisionner.sh staging --arret" ;;
    *) echo "programme hors DomiAffaire : l'arrêter vous-même, ou libérer le port" ;;
  esac
}

verifier_ports() {
  etape "Ports ($PORTS)"
  local port service tenant projet_tenant
  for port in $PORTS; do
    service="$(service_du_port "$port")"
    if [ -n "$(docker ps -q --filter "label=com.docker.compose.project=$PROJET" \
                 --filter "label=com.docker.compose.service=$service" --filter status=running 2> /dev/null)" ]; then
      ok "port $port tenu par ce même environnement (projet $PROJET, service $service) : relance"
      continue
    fi
    curl -s -o /dev/null --max-time 2 "http://localhost:$port/"
    if [ $? -eq 7 ]; then
      ok "port $port libre"
      continue
    fi
    tenant="$(docker ps --filter "publish=$port" --format '{{.Names}}' 2> /dev/null | head -n 1)"
    projet_tenant=""
    [ -n "$tenant" ] && projet_tenant="$(docker inspect -f '{{index .Config.Labels "com.docker.compose.project"}}' "$tenant" 2> /dev/null)"
    echo "Le port $port est déjà utilisé${tenant:+ par le conteneur $tenant}${projet_tenant:+ (projet $projet_tenant)}." >&2
    echec "port $port occupé ; pour l'arrêter : $(commande_arret "$projet_tenant"). Le script n'arrête rien lui-même."
  done
}

# ---------- 3. .env ----------
# hasard_base64 <octets> / hasard_url <octets> : valeurs aléatoires, sans openssl ni python (Git Bash et Linux).
hasard_base64() { head -c "$1" /dev/urandom | base64 | tr -d '\n'; }
hasard_url() { head -c "$1" /dev/urandom | base64 | tr '+/' '-_' | tr -d '=\n'; }

preparer_env() {
  etape "Fichier .env"
  if [ -f .env ]; then
    if [ -n "${JWT_SECRET:-}" ]; then
      ok ".env présent, non modifié ; JWT_SECRET pris dans l'environnement du poste"
    elif grep -Eq '^[[:space:]]*JWT_SECRET=[^[:space:]]' .env; then
      ok ".env présent, non modifié"
    else
      echo "Le fichier .env existe mais JWT_SECRET y est vide. Le script ne modifie pas un .env existant." >&2
      echo "Pour le remplir (clé aléatoire, non affichée), lancer à la racine du dépôt :" >&2
      # shellcheck disable=SC2016  # commande à recopier telle quelle : $( ) ne doit pas être évalué ici
      echo '  sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$(head -c 48 /dev/urandom | base64 | tr -d '"'"'\n'"'"')|" .env' >&2
      echo "puis relancer : bash infra/provisionner.sh $ENV_DEMANDE" >&2
      exit 1
    fi
    return
  fi
  [ -f .env.example ] || echec ".env.example introuvable : le dossier n'est pas un clone complet du dépôt"
  local temporaire=.env.provisionner.$$
  (
    umask 077
    sed -e "s|^JWT_SECRET=.*|JWT_SECRET=$(hasard_base64 48)|" \
        -e "s|^ACCOUNTANT_SIGNUP_CODE=.*|ACCOUNTANT_SIGNUP_CODE=$(hasard_url 18)|" .env.example > "$temporaire"
  ) || { rm -f "$temporaire"; echec "création de .env impossible"; }
  if ! grep -Eq '^JWT_SECRET=[A-Za-z0-9+/=]{64}$' "$temporaire" \
     || ! grep -Eq '^ACCOUNTANT_SIGNUP_CODE=[A-Za-z0-9_-]{24}$' "$temporaire"; then
    rm -f "$temporaire"; echec "création de .env impossible (valeurs aléatoires non écrites)"
  fi
  # Si un autre .env est apparu entre-temps, on ne l'écrase pas.
  if [ -e .env ]; then
    rm -f "$temporaire"; echec "un fichier .env est apparu pendant la création : laissé tel quel, relancer la commande"
  fi
  mv -n "$temporaire" .env || { rm -f "$temporaire"; echec "création de .env impossible"; }
  ok ".env créé depuis .env.example : JWT_SECRET (48 octets) et ACCOUNTANT_SIGNUP_CODE tirés au hasard, non affichés"
}

verifier_configuration() {
  "${COMPOSE[@]}" config -q || echec "configuration compose incomplète (voir le message ci-dessus et .env.example)"
}

# ---------- 4 et 5. lancement et contrôle ----------
controle_v0() {
  local fin=$((SECONDS + ${SMOKE_DELAI:-180})) code=000 page
  etape "Contrôle de v0 (pas d'actuator dans v0 : route publique et page du client)"
  until code="$(curl -s -o /dev/null --max-time 5 -w '%{http_code}' http://localhost:8080/api/visitors/packs)"; [ "$code" = 200 ]; do
    [ "$SECONDS" -lt "$fin" ] || echec "API v0 : /api/visitors/packs répond $code au lieu de 200 ; journaux : docker compose -p domiaffaire logs api"
    sleep 3
  done
  ok "route publique /api/visitors/packs (HTTP 200)"
  page="$(curl -s --max-time 10 http://localhost:4200/)"
  grep -q '<app-root' <<< "$page" || echec "client v0 : la page de http://localhost:4200 n'a pas la balise <app-root>"
  ok "page du client servie (<app-root>)"
}

lancer_compose() {
  etape "Démarrage : ${COMPOSE[*]} up --build -d"
  verifier_configuration
  "${COMPOSE[@]}" up --build -d || echec "démarrage impossible (voir les messages ci-dessus)"
}

lancer_actuelle() {
  lancer_compose
  etape "Contrôle : scripts/smoke-test.sh"
  bash scripts/smoke-test.sh http://localhost:8080 http://localhost:4200 || echec "smoke test en échec ; journaux : docker compose logs api web"
}

lancer_v0() {
  lancer_compose
  controle_v0
}

lancer_staging() {
  if [ -n "$VERSION" ]; then
    etape "Staging, version $VERSION : images publiées (scripts/deploy.sh télécharge puis lance le smoke test)"
    bash scripts/deploy.sh "$VERSION" || exit 1
  else
    VERSION="local-$(git rev-parse --short HEAD)" || echec "commit courant illisible"
    etape "Staging sans version : CONSTRUCTION LOCALE des images depuis le code de ce dossier ($VERSION), sans téléchargement"
    bash scripts/construire-images.sh "$VERSION" || echec "construction des images impossible"
    DEPLOY_PULL=non bash scripts/deploy.sh "$VERSION" || exit 1
  fi
}

# verifier_mot_de_passe_sonar : exigé en variable (sauf si un jeton SONAR_TOKEN est donné), jamais affiché.
verifier_mot_de_passe_sonar() {
  [ -n "${SONAR_TOKEN:-}" ] && { ok "SONAR_TOKEN donné : serveur SonarQube déjà préparé"; return; }
  local p="${SONAR_ADMIN_PASSWORD:-}"
  if [ -z "$p" ]; then
    echo "SONAR_ADMIN_PASSWORD est exigé pour « mesure » : sur un serveur SonarQube neuf, il remplace admin/admin ;" >&2
    echo "sur un serveur déjà préparé, donner le même. Le saisir sans l'afficher, puis relancer :" >&2
    echo '  read -rsp "Mot de passe admin SonarQube : " SONAR_ADMIN_PASSWORD; echo' >&2
    echo '  export SONAR_ADMIN_PASSWORD' >&2
    echo "  bash infra/provisionner.sh mesure" >&2
    echo "Règles de SonarQube : au moins 12 caractères, dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial." >&2
    exit 1
  fi
  if [ "${#p}" -lt 12 ] || ! [[ "$p" =~ [A-Z] ]] || ! [[ "$p" =~ [a-z] ]] || ! [[ "$p" =~ [0-9] ]] || ! [[ "$p" =~ [^A-Za-z0-9] ]]; then
    echec "SONAR_ADMIN_PASSWORD ne suit pas les règles de SonarQube (12 caractères ou plus, dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial) ; valeur non affichée"
  fi
  ok "SONAR_ADMIN_PASSWORD donné (non affiché)"
}

verifier_clone_normal() {
  # Dans un « git worktree » ou un sous-module, .git est un fichier qui pointe vers un chemin du poste : ce chemin
  # n'existe pas dans le conteneur « analyse » (dépôt monté sur /repo), et git archive échoue
  # (essai 7 de l'action 15 : « fatal: not a git repository: /repo/C:/.../.git/worktrees/action15 »).
  [ -d .git ] || echec "« mesure » demande un clone normal (git clone), pas un git worktree : ici, .git est un fichier. Voir infra/README.md, « Mesure »."
  ok "clone normal (.git est un dossier)"
}

attendre_sonarqube() {
  local fin=$((SECONDS + ${SONAR_DELAI:-600})) etat=""
  etape "Attente de SonarQube (jusqu'à ${SONAR_DELAI:-600} s ; le premier démarrage prend plusieurs minutes)"
  until etat="$(curl -s --max-time 5 http://localhost:9000/api/system/status)"; grep -q '"status":"UP"' <<< "$etat"; do
    [ "$SECONDS" -lt "$fin" ] || echec "SonarQube n'est pas prêt (réponse : ${etat:-aucune}) ; journaux : docker compose -p domiaffaire logs sonarqube"
    sleep 5
  done
  ok "SonarQube prêt sur http://localhost:9000"
}

lancer_mesure() {
  [ -z "$(git status --porcelain -- docs/mesures)" ] \
    || echec "docs/mesures contient déjà des changements non commités : la comparaison serait faussée (voir git status)"
  if [ -z "$(docker ps -q --filter "label=com.docker.compose.project=$PROJET" --filter label=com.docker.compose.service=api --filter status=running)" ]; then
    lancer_v0
  else
    ok "v0 déjà lancée (projet $PROJET)"
    controle_v0
  fi
  etape "SonarQube de mesure : ${COMPOSE[*]} --profile sonarqube up -d sonarqube"
  "${COMPOSE[@]}" --profile sonarqube up -d sonarqube || echec "démarrage de SonarQube impossible"
  attendre_sonarqube
  local journal code
  journal="analyse-sortie/provisionner/mesure-$(date +%Y%m%d-%H%M%S).log"
  mkdir -p "$(dirname "$journal")"
  etape "Mesures v0 : ${COMPOSE[*]} run --rm -T analyse (sortie aussi dans $journal)"
  "${COMPOSE[@]}" run --rm -T analyse 2>&1 | tee "$journal"
  code="${PIPESTATUS[0]}"
  [ -z "$(git status --porcelain -- docs/mesures)" ] \
    || echec "docs/mesures a changé pendant la mesure : ne rien commiter, voir git status"
  ok "docs/mesures inchangé"
  bilan_mesures "$journal" "$code"
}

# bilan_mesures <journal> <code> : lit la sortie de « analyse » (scripts/lancer-analyses.sh, non modifié).
# Chaque scripts/analyse-*.sh sort avec le code 1 dès qu'une ligne est « DIFFÉRENT », et aussi s'il plante.
#   - réussite : code 0 ; ou code 1 avec, pour seules différences, « S4 npm audit » et « S4 Trivy » (elles dépendent
#     de la base de vulnérabilités du jour, comme le dit analyse-wassim.sh), chaque script en écart étant allé
#     jusqu'à sa ligne « == Terminé » ;
#   - échec : toute autre ligne « DIFFÉRENT », pas de résumé (préparation de SonarQube ou plantage), ou un script en
#     écart sans sa ligne « == Terminé » (arrêté en route).
bilan_mesures() {
  local journal="$1" code="$2" texte permis autres script section sans_fin=""
  local motif_permis='^ *DIFFÉRENT +S4 (npm audit|Trivy)([ ,]|$)'
  texte="$(tr -d '\r' < "$journal")"
  permis="$(grep -E "$motif_permis" <<< "$texte")"
  autres="$(grep -E '^ *DIFFÉRENT ' <<< "$texte" | grep -v -E "$motif_permis")"
  if [ "$code" -ne 0 ]; then
    grep -qx '################ Résumé ################' <<< "$texte" \
      || echec "les mesures se sont arrêtées avant leur résumé (code $code : préparation de SonarQube ou plantage) ; journal : $journal"
    while IFS= read -r script; do
      [ -n "$script" ] || continue
      section="$(awk -v debut="################ $script ################" \
        '$0 == debut { dedans = 1; next } /^################ / { dedans = 0 } dedans' <<< "$texte")"
      grep -q '^== Terminé' <<< "$section" || sans_fin="$sans_fin $script"
    done < <(awk 'dedans; /^################ Résumé ################$/ { dedans = 1 }' <<< "$texte" \
               | sed -n 's/^ *ÉCART OU ERREUR *//p')
  fi
  [ -z "$sans_fin" ] \
    || echec "script arrêté avant sa ligne « == Terminé » (plantage) :$sans_fin ; journal : $journal"
  if [ -n "$autres" ]; then
    echo "Différences hors npm audit et Trivy :" >&2
    echo "$autres" >&2
    echec "au moins une mesure v0 n'est plus identique : ne rien changer dans docs/mesures, signaler à l'équipe ; journal : $journal"
  fi
  if [ "$code" -ne 0 ] && [ -z "$permis" ]; then
    echec "les mesures se sont arrêtées avec le code $code sans différence reconnue ; journal : $journal"
  fi
  if [ -n "$permis" ]; then
    echo "Écarts permis (base de vulnérabilités du jour, pas un changement du code de v0) :"
    echo "$permis"
  fi
  ok "mesures terminées : toutes les autres comparaisons sont « identique » (journal : $journal)"
}

# arreter : « docker stop » des conteneurs de ce projet compose, repérés par leurs étiquettes. Pas besoin de .env
# ni de JWT_SECRET pour arrêter ; rien n'est supprimé (conteneurs, réseau et volumes gardés, « up » les relance).
# v0 : l'application seulement ; mesure : tout le projet domiaffaire (application v0, SonarQube et sa base).
arreter() {
  etape "Arrêt de « $ENV_DEMANDE » (projet $PROJET) : rien n'est supprimé"
  local filtres=(--filter "label=com.docker.compose.project=$PROJET" --filter status=running) ids service
  if [ "$ENV_DEMANDE" = v0 ]; then
    ids=""
    for service in api web mongo; do
      ids="$ids $(docker ps -q "${filtres[@]}" --filter "label=com.docker.compose.service=$service")"
    done
  else
    ids="$(docker ps -q "${filtres[@]}")"
  fi
  # shellcheck disable=SC2086  # liste d'identifiants séparés par des espaces
  if [ -z "$(echo $ids)" ]; then
    ok "aucun conteneur en marche pour « $ENV_DEMANDE » : rien à arrêter"
  else
    # shellcheck disable=SC2086
    docker stop $ids > /dev/null || echec "arrêt impossible"
    ok "arrêté ; relancer : bash infra/provisionner.sh $ENV_DEMANDE${VERSION:+ $VERSION}"
  fi
}

# ---------- programme ----------
verifier_outils
if [ "$ARRET" = oui ]; then
  arreter
  exit 0
fi
if [ "$ENV_DEMANDE" = mesure ]; then
  verifier_clone_normal
  verifier_mot_de_passe_sonar
fi
verifier_ports
preparer_env
case "$ENV_DEMANDE" in
  actuelle) lancer_actuelle ;;
  v0) lancer_v0 ;;
  staging) lancer_staging ;;
  mesure) lancer_mesure ;;
esac
echo "Environnement « $ENV_DEMANDE » prêt : client http://localhost:4200 , API http://localhost:8080$([ "$ENV_DEMANDE" = mesure ] && echo ' , SonarQube http://localhost:9000')"
echo "Arrêt (données gardées) : bash infra/provisionner.sh $ENV_DEMANDE --arret"
exit 0
