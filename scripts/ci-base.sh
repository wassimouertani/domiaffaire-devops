#!/usr/bin/env bash
# Commit de base de l'analyse du pipeline (lignes « base=… » et « date=… » pour $GITHUB_OUTPUT).
#   pull_request : le pipeline analyse le commit de fusion ; base = 1er parent (develop), datée du point de départ
#                  de la PR (merge-base), pour que tout ce que la PR a écrit soit du nouveau code ;
#   push         : base = commit d'avant le push (sinon le parent).
#   bash scripts/ci-base.sh <événement> <github.event.before>
set -euo pipefail
if [ "$1" = pull_request ]; then
  echo "base=$(git rev-parse HEAD^1)"
  echo "date=$(git merge-base HEAD^1 HEAD^2)"
else
  b="${2:-}"
  git cat-file -e "${b}^{commit}" 2>/dev/null || b="$(git rev-parse HEAD^1)"
  echo "base=$b"
  echo "date=$b"
fi
