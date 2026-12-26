#!/usr/bin/env bash
# Données de départ des sessions de qualité en usage (action 25) : les mêmes sur v0 et sur le staging.
#   bash scripts/donnees-demo.sh v0         application lancée par
#                                           « docker compose --env-file .env --env-file infra/env/v0.env up »
#   bash scripts/donnees-demo.sh staging    application lancée par « bash scripts/deploy.sh <version> »
#   Ajouter --vider pour effacer d'abord les données de cet environnement (comptes, demandes, packs, FAQ...).
#
# Crée : 1 administrateur, 3 packs et 4 questions fréquentes. Sans pack, une demande de domiciliation est impossible.
# L'application n'a aucun moyen de créer le premier administrateur : le compte est inscrit par l'API (mot de passe
# haché par elle), puis son rôle est changé dans MongoDB. Packs et FAQ passent ensuite par l'API d'administration.
#
# Variables : ADMIN_PASSWORD obligatoire (8 caractères ou plus, avec minuscule, majuscule et chiffre), jamais écrite
#   dans le dépôt ; API_URL (défaut http://localhost:8080) ; PROJET (nom du projet compose, si différent du défaut).
# Code de sortie : 0 si l'environnement contient exactement ces packs et ces questions, 1 sinon.
set -uo pipefail

echec() { echo "ÉCHEC : $*" >&2; exit 1; }

case "${1:-}" in
  v0) PROJET="${PROJET:-domiaffaire}" ;;
  staging) PROJET="${PROJET:-domiaffaire-staging}" ;;
  *) echec "usage : bash scripts/donnees-demo.sh v0|staging [--vider]" ;;
esac
VIDER="${2:-}"
[ -z "$VIDER" ] || [ "$VIDER" = "--vider" ] || echec "option inconnue : $VIDER"

API="${API_URL:-http://localhost:8080}"
EMAIL="admin@demo.test"
MDP="${ADMIN_PASSWORD:?ADMIN_PASSWORD manquant}"
[[ "$MDP" =~ ^[A-Za-z0-9!@#%*_.-]{8,}$ && "$MDP" =~ [a-z] && "$MDP" =~ [A-Z] && "$MDP" =~ [0-9] ]] \
  || echec "ADMIN_PASSWORD : 8 caractères ou plus, minuscule, majuscule et chiffre, symboles permis ! @ # % * _ . -"

PACKS=(
  '{"designation":"Starter","price":50,"description":"Adresse du siège et réception du courrier."}'
  '{"designation":"Business","price":70,"description":"Pack Starter et numérisation du courrier."}'
  '{"designation":"Premium","price":100,"description":"Pack Business et accompagnement administratif."}'
)
FAQS=(
  '{"question":"Qu’est-ce que la domiciliation ?","answer":"C’est l’adresse administrative de votre entreprise."}'
  '{"question":"Quels documents préparer ?","answer":"La CIN, la dénomination et, pour une société, un extrait RNE."}'
  '{"question":"Comment suivre ma demande ?","answer":"Depuis votre espace client, une fois connecté."}'
  '{"question":"Comment payer ?","answer":"Par trimestre, par semestre ou par an, au choix dans le formulaire."}'
)

# --- 1. la bonne application est-elle lancée ? ---
# L'adresse de l'API est la même pour v0 et le staging : on vérifie donc le conteneur MongoDB du projet demandé.
MONGO="$(docker ps -q --filter "label=com.docker.compose.project=$PROJET" --filter "label=com.docker.compose.service=mongo")"
[ -n "$MONGO" ] || echec "MongoDB du projet « $PROJET » n'est pas lancée"
[ -n "$(docker ps -q --filter "label=com.docker.compose.project=$PROJET" --filter "label=com.docker.compose.service=api")" ] \
  || echec "l'API du projet « $PROJET » n'est pas lancée"
mongo() { docker exec -i "$MONGO" mongosh --quiet domi_db --eval "$1"; }

# requete <méthode> <chemin> [corps JSON] : remplit CODE et CORPS. Le corps passe par l'entrée standard.
JETON=""
requete() {
  local reponse
  reponse="$(printf '%s' "${3:-}" | curl -s --max-time 20 -X "$1" -w $'\n%{http_code}' \
    -H 'Content-Type: application/json' ${JETON:+-H "Authorization: Bearer $JETON"} \
    --data-binary @- "$API$2")" || echec "l'API ne répond pas ($API$2)"
  CODE="${reponse##*$'\n'}"
  CORPS="${reponse%$'\n'*}"
}

requete GET /api/visitors/packs
[ "$CODE" = 200 ] || echec "packs : HTTP $CODE"

# --- 2. remise à zéro, seulement si elle est demandée ---
if [ "$VIDER" = "--vider" ]; then
  # Les salles (« room ») sont recréées par l'API à son démarrage seulement : on les garde.
  mongo 'db.getCollectionNames().filter(c => !/^rooms?$/i.test(c)).forEach(c => db.getCollection(c).deleteMany({}))' \
    > /dev/null || echec "remise à zéro impossible"
  echo "ok     : données de « $PROJET » effacées"
fi

# --- 3. administrateur ---
if [ "$(mongo "db.users.countDocuments({email: '$EMAIL'})" | tr -d '\r')" = 0 ]; then
  # Corps multipart écrit sur l'entrée standard : ni fichier temporaire, ni mot de passe dans la ligne de commande.
  LIMITE="----donneesdemo$RANDOM$RANDOM"
  CODE="$({
    printf -- '--%s\r\nContent-Disposition: form-data; name="image"; filename="a.png"\r\n' "$LIMITE"
    printf 'Content-Type: image/png\r\n\r\n'
    printf '%s' 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=' | base64 -d
    printf '\r\n--%s\r\nContent-Disposition: form-data; name="signupRequest"\r\n' "$LIMITE"
    printf 'Content-Type: application/json\r\n\r\n'
    printf '{"email":"%s","pwd":"%s","firstName":"Admin","lastName":"Demo","phoneNumber":"21234567","role":"CLIENT"}' \
      "$EMAIL" "$MDP"
    printf '\r\n--%s--\r\n' "$LIMITE"
  } | curl -s --max-time 20 -o /dev/null -w '%{http_code}' -X POST \
    -H "Content-Type: multipart/form-data; boundary=$LIMITE" --data-binary @- "$API/api/auth/signup")"
  [ "$CODE" = 201 ] || echec "inscription de l'administrateur : HTTP $CODE"
  mongo "db.users.updateOne({email: '$EMAIL'}, {\$set: {userRole: 'ADMIN', name: 'Admin Demo'}})" > /dev/null \
    || echec "changement de rôle impossible"
fi
requete POST /api/auth/login "{\"email\":\"$EMAIL\",\"pwd\":\"$MDP\"}"
JETON="$(printf '%s' "$CORPS" | sed -n 's/.*"jwt":"\([^"]*\)".*/\1/p')"
[ "$CODE" = 200 ] && [ -n "$JETON" ] \
  || echec "connexion de l'administrateur : HTTP $CODE (autre mot de passe qu'à la création ? relancer avec --vider)"
echo "ok     : administrateur $EMAIL"

# --- 4. packs et questions fréquentes : créés si la liste est vide, puis vérifiés ---
# cle : ce qui identifie un élément ; la liste publique doit contenir exactement les éléments ci-dessus.
remplir() {
  local nom="$1" cle="$2" element valeur
  shift 2
  requete GET "/api/visitors/$nom"
  if [ "$CORPS" = "[]" ]; then
    for element in "$@"; do
      requete POST "/api/admin/$nom" "$element"
      [ "$CODE" = 200 ] || echec "création dans $nom : HTTP $CODE $CORPS"
    done
    requete GET "/api/visitors/$nom"
  fi
  [ "$(grep -o "\"$cle\":" <<< "$CORPS" | wc -l)" -eq $# ] \
    || echec "$nom : le contenu n'est pas celui des sessions (relancer avec --vider, qui efface TOUTES les données)"
  for element in "$@"; do
    valeur="$(sed "s/.*\(\"$cle\":\"[^\"]*\"\).*/\1/" <<< "$element")"
    [[ "$CORPS" == *"$valeur"* ]] || echec "$nom : $valeur absent (relancer avec --vider, qui efface TOUTES les données)"
  done
  echo "ok     : $# éléments dans $nom"
}
remplir packs designation "${PACKS[@]}"
remplir faqs question "${FAQS[@]}"

echo "Données de départ prêtes sur « $PROJET » : $(mongo 'db.users.countDocuments({userRole: "CLIENT"})' | tr -d '\r') compte(s) client."
