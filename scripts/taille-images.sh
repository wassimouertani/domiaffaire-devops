#!/usr/bin/env bash
# Taille des images Docker de DomiAffaire, avant et après le build multi-étapes (action 15, tableau de bord).
#   bash scripts/taille-images.sh
#
# « avant » : l'étape de build construite seule (docker build --target build), c'est-à-dire ce qu'on livrerait
#   sans multi-étapes : JDK, Maven, dépendances et sources pour l'API ; Node, node_modules et sources pour le client.
# « après » : l'image finale (étape d'exécution), celle que construisent compose.yaml et scripts/construire-images.sh.
# Code mesuré : api/ et web-client-07-06-2024/ du dossier courant, avec les Dockerfiles de docker/api et docker/web.
#
# Taille = taille décompressée = somme des couches données par « docker history ». Cette valeur est la même
# avec le stockage classique (overlay2, runners GitHub) et avec celui de containerd (Docker Desktop récent).
# « docker image inspect --format {{.Size}} » ne convient pas : il donne la taille décompressée dans le premier cas
# et la taille compressée dans le second.
#
# Images créées : domiaffaire-taille/api et domiaffaire-taille/web, étiquettes « avant » et « apres » (noms propres à
# ce script ; aucune autre image n'est modifiée ni supprimée). Journaux de build et tableau Markdown dans
# analyse-sortie/taille-images/ (hors docs/, non commité). Rien n'est lancé : aucun conteneur, aucun port.
set -euo pipefail

cd "$(dirname "$0")/.."
SORTIE="${SORTIE:-analyse-sortie/taille-images}"
mkdir -p "$SORTIE"
TABLEAU="$SORTIE/taille-images.md"

command -v docker > /dev/null || { echo "docker est introuvable" >&2; exit 1; }
docker info > /dev/null 2>&1 || { echo "Docker ne répond pas (Docker Desktop est-il lancé ?)" >&2; exit 1; }

# taille <image> : somme des couches en octets (docker history --human=false donne des octets).
taille() { docker history --human=false --format '{{.Size}}' "$1" | awk '{ s += $1 } END { printf "%d", s }'; }
# mo <octets> : mégaoctets décimaux (10^6), une décimale, virgule française.
mo() { awk -v o="$1" 'BEGIN { printf "%.1f", o / 1000000 }' | tr . ,; }

# construire <nom> <dossier du code> <dossier du Dockerfile> : images « avant » et « apres », journal dans $SORTIE.
construire() {
  local nom="$1" code="$2" dossier="$3" image="domiaffaire-taille/$1"
  echo "Construction de $image:avant (--target build) et $image:apres, code $code, Dockerfile $dossier/Dockerfile"
  docker build --progress=plain --target build --build-context "code=$code" -t "$image:avant" "$dossier" \
    > "$SORTIE/build-$nom-avant.log" 2>&1 || { echo "Échec du build ($SORTIE/build-$nom-avant.log)" >&2; exit 1; }
  docker build --progress=plain --build-context "code=$code" -t "$image:apres" "$dossier" \
    > "$SORTIE/build-$nom-apres.log" 2>&1 || { echo "Échec du build ($SORTIE/build-$nom-apres.log)" >&2; exit 1; }
}

# ligne <nom> <dossier du Dockerfile> : une ligne du tableau Markdown.
ligne() {
  local image="domiaffaire-taille/$1" avant apres bases
  avant="$(taille "$image:avant")"
  apres="$(taille "$image:apres")"
  # Images de base des deux étapes, lues dans le Dockerfile (première = build, dernière = exécution).
  bases="$(awk 'toupper($1) == "FROM" { print $2 }' "$2/Dockerfile" | paste -sd '>' - | sed 's/>/ → /g')"
  printf '| %s | %s Mo | %s Mo | −%s %% | `%s` |\n' "$1" "$(mo "$avant")" "$(mo "$apres")" \
    "$(awk -v a="$avant" -v b="$apres" 'BEGIN { printf "%.1f", (a - b) * 100 / a }' | tr . ,)" "$bases"
}

construire api api docker/api
construire web web-client-07-06-2024 docker/web

{
  echo "Mesure du $(date '+%Y-%m-%d %H:%M'), commit $(git rev-parse --short HEAD)$(git diff --quiet HEAD -- docker api web-client-07-06-2024 || echo ' (avec des modifications non commitées)'), Docker $(docker version --format '{{.Server.Version}}')."
  echo
  echo '| Image | Avant : étape de build seule | Après : image finale (multi-étapes) | Réduction | Images de base (build → exécution) |'
  echo '|---|---|---|---|---|'
  ligne api docker/api
  ligne web docker/web
} | tee "$TABLEAU"
echo
echo "Tableau écrit dans $TABLEAU ; journaux des builds dans $SORTIE/"
