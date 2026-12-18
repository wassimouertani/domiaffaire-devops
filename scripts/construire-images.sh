#!/usr/bin/env bash
# Construit les images de staging de DomiAffaire (action 16) à partir du code courant du dépôt.
#   bash scripts/construire-images.sh <version>
# Résultat : <REGISTRE>/domiaffaire-api et <REGISTRE>/domiaffaire-web, chacune avec 2 étiquettes :
#   <version> (1.0.<n° d'exécution du pipeline>) et le commit court (retrouver le code exact d'une version).
# Mêmes Dockerfiles multi-étapes que l'environnement de mesure v0 (docker/v0/{api,web}) : seul le code donné
# en contexte « code » change (ici les dossiers api/ et web-client-07-06-2024/ du commit courant).
# REGISTRE : défaut ghcr.io/wassimouertani. La publication (docker push) est faite par le pipeline, pas ici.
set -euo pipefail

VERSION="${1:?version manquante. Usage : bash scripts/construire-images.sh <version>}"
REGISTRE="${REGISTRE:-ghcr.io/wassimouertani}"
cd "$(dirname "$0")/.."

commit="$(git rev-parse HEAD)"
court="${commit:0:7}"
# Étiquettes OCI : « source » rattache le paquet GHCR au dépôt ; « revision » et « version » tracent la livraison.
etiquettes=(
  --label "org.opencontainers.image.source=https://github.com/wassimouertani/domiaffaire-devops"
  --label "org.opencontainers.image.revision=$commit"
  --label "org.opencontainers.image.version=$VERSION"
)

construire() {   # construire <nom> <dossier du code> <dossier du Dockerfile> <description>
  echo "Image $REGISTRE/$1:$VERSION (commit $court)"
  docker build "${etiquettes[@]}" --label "org.opencontainers.image.description=$4" \
    --build-context "code=$2" -t "$REGISTRE/$1:$VERSION" -t "$REGISTRE/$1:$court" "$3"
}

construire domiaffaire-api api docker/v0/api "DomiAffaire : API Spring Boot"
construire domiaffaire-web web-client-07-06-2024 docker/v0/web "DomiAffaire : client web Angular (nginx)"
