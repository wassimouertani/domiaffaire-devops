#!/usr/bin/env bash
# Taille des images Docker de DomiAffaire, avant et après le build multi-étapes (action 15, tableau de bord).
#   bash scripts/taille-images.sh
#
# « avant » : l'étape de build construite seule (docker build --target build), c'est-à-dire ce qu'on livrerait
#   sans multi-étapes : JDK, Maven, dépendances et sources pour l'API ; Node, node_modules et sources pour le client.
# « après » : l'image finale (étape d'exécution), celle que construisent compose.yaml et scripts/construire-images.sh.
#   API : deux images finales, avec l'image d'exécution de v0 (jammy) et avec celle par défaut (alpine).
# Code mesuré : api/ et web-client-07-06-2024/ du dossier courant, avec les Dockerfiles de docker/api et docker/web
# et leurs valeurs par défaut (client en configuration production).
#
# Taille = taille décompressée = somme des couches données par « docker history ». Cette valeur est la même
# avec le stockage classique (overlay2, runners GitHub) et avec celui de containerd (Docker Desktop récent).
# « docker image inspect --format {{.Size}} » ne convient pas : il donne la taille décompressée dans le premier cas
# et la taille compressée dans le second.
#
# Images créées : domiaffaire-taille/api (avant, apres-jammy, apres-alpine) et domiaffaire-taille/web (avant, apres),
# noms propres à ce script ; aucune autre image n'est modifiée ni supprimée. Journaux de build et tableau Markdown
# dans analyse-sortie/taille-images/ (hors docs/, non commité). Rien n'est lancé : aucun conteneur, aucun port.
set -euo pipefail

cd "$(dirname "$0")/.."
SORTIE="${SORTIE:-analyse-sortie/taille-images}"
mkdir -p "$SORTIE"
TABLEAU="$SORTIE/taille-images.md"
JAMMY=eclipse-temurin:17-jre-jammy
ALPINE=eclipse-temurin:17-jre-alpine

command -v docker > /dev/null || { echo "docker est introuvable" >&2; exit 1; }
docker info > /dev/null 2>&1 || { echo "Docker ne répond pas (Docker Desktop est-il lancé ?)" >&2; exit 1; }

# taille <image> : somme des couches en octets (docker history --human=false donne des octets).
taille() { docker history --human=false --format '{{.Size}}' "$1" | awk '{ s += $1 } END { printf "%d", s }'; }
# mo <octets> : mégaoctets décimaux (10^6), une décimale, virgule française.
mo() { awk -v o="$1" 'BEGIN { printf "%.1f", o / 1000000 }' | tr . ,; }

# construire <étiquette> <dossier du code> <dossier du Dockerfile> [options de docker build...] :
# image domiaffaire-taille/<nom du dossier du Dockerfile>:<étiquette>, journal dans $SORTIE.
construire() {
  local etiquette="$1" code="$2" dossier="$3"; shift 3
  local image journal
  image="domiaffaire-taille/$(basename "$dossier"):$etiquette"
  journal="$SORTIE/build-$(basename "$dossier")-$etiquette.log"
  echo "Construction de $image (code $code, $dossier/Dockerfile${*:+, $*})"
  docker build --progress=plain "$@" --build-context "code=$code" -t "$image" "$dossier" > "$journal" 2>&1 \
    || { echo "Échec du build ($journal)" >&2; exit 1; }
}

# ligne <libellé> <image avant> <image après> <images de base> : une ligne du tableau Markdown.
ligne() {
  local avant apres
  avant="$(taille "$2")"
  apres="$(taille "$3")"
  printf '| %s | %s Mo | %s Mo | −%s %% | `%s` |\n' "$1" "$(mo "$avant")" "$(mo "$apres")" \
    "$(awk -v a="$avant" -v b="$apres" 'BEGIN { printf "%.1f", (a - b) * 100 / a }' | tr . ,)" "$4"
}

# L'étape de build ne dépend pas de l'image d'exécution : un seul « avant » pour l'API.
construire avant api docker/api --target build
construire apres-jammy api docker/api --build-arg "IMAGE_JRE=$JAMMY"
construire apres-alpine api docker/api --build-arg "IMAGE_JRE=$ALPINE"
construire avant web-client-07-06-2024 docker/web --target build
construire apres web-client-07-06-2024 docker/web

I=domiaffaire-taille
{
  echo "Mesure du $(date '+%Y-%m-%d %H:%M'), commit $(git rev-parse --short HEAD)$(git diff --quiet HEAD -- docker api web-client-07-06-2024 || echo ' (avec des modifications non commitées)'), Docker $(docker version --format '{{.Server.Version}}')."
  echo
  echo '| Image | Avant : étape de build seule | Après : image finale (multi-étapes) | Réduction | Images de base (build → exécution) |'
  echo '|---|---|---|---|---|'
  ligne "API, exécution jammy (v0)" "$I/api:avant" "$I/api:apres-jammy" "maven:3.9-eclipse-temurin-17 → $JAMMY"
  ligne "API, exécution alpine (version actuelle, staging)" "$I/api:avant" "$I/api:apres-alpine" "maven:3.9-eclipse-temurin-17 → $ALPINE"
  ligne "Client web (production)" "$I/web:avant" "$I/web:apres" "node:20.19.4-alpine → nginx:1.27-alpine"
} | tee "$TABLEAU"
echo
echo "Tableau écrit dans $TABLEAU ; journaux des builds dans $SORTIE/"
