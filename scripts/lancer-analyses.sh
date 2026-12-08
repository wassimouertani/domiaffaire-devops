#!/usr/bin/env bash
# Point d'entrée du service `analyse` (compose.yaml).
#   docker compose run --rm analyse                              -> lance tous les scripts/analyse-*.sh
#   docker compose run --rm analyse scripts/analyse-wassim.sh    -> lance seulement les scripts donnés
# Chaque script compare ses chiffres avec docs/mesures/v0 et sort en erreur s'il y a une différence.

set -uo pipefail

if [ "$#" -gt 0 ]; then scripts=("$@"); else scripts=(scripts/analyse-*.sh); fi

resultats=()
statut=0
for s in "${scripts[@]}"; do
  echo
  echo "################ $s ################"
  # tr -d '\r' : les scripts peuvent avoir des fins de ligne Windows sur un poste Windows.
  if bash <(tr -d '\r' < "$s"); then
    resultats+=("  OK                 $s")
  else
    resultats+=("  ÉCART OU ERREUR    $s")
    statut=1
  fi
done

echo
echo "################ Résumé ################"
printf '%s\n' "${resultats[@]}"
exit "$statut"
