#!/usr/bin/env bash
# Commit de base de l'analyse du pipeline (lignes « base=… » et « date=… » pour $GITHUB_OUTPUT).
#   pull_request : le pipeline analyse le commit de fusion ; base = 1er parent (develop), datée du point de départ
#                  de la PR, pour que tout ce que la PR a écrit soit du nouveau code. Le point de départ est le
#                  parent du plus ancien commit propre à la PR, et non le merge-base : quand la branche a intégré
#                  develop, le merge-base devient le dernier commit de develop, plus récent que les premiers commits
#                  de la PR, qui échappaient alors aux conditions du nouveau code (constaté sur la PR #47) ;
#   push         : base = commit d'avant le push (sinon le parent).
#   bash scripts/ci-base.sh <événement> <github.event.before>
set -euo pipefail
if [ "$1" = pull_request ]; then
  echo "base=$(git rev-parse HEAD^1)"
  propres="$(git rev-list --reverse HEAD^1..HEAD^2)"   # commits de la PR absents de develop, du plus ancien
  premier="${propres%%$'\n'*}"
  echo "date=$(git rev-parse "${premier:-HEAD^2}^1")"
else
  b="${2:-}"
  git cat-file -e "${b}^{commit}" 2>/dev/null || b="$(git rev-parse HEAD^1)"
  echo "base=$b"
  echo "date=$b"
fi
