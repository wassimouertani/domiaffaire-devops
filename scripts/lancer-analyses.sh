#!/usr/bin/env bash
# Point d'entrée du service `analyse` (compose.yaml).
#   docker compose run --rm analyse                              -> lance tous les scripts/analyse-*.sh
#   docker compose run --rm analyse scripts/analyse-wassim.sh    -> lance seulement les scripts donnés
# Pour mesurer v0 (tests HTTP sur son API), ajouter après « docker compose » :
#   --env-file .env --env-file infra/env/v0.env      (voir compose.yaml et infra/env/v0.env)
# Chaque script compare ses chiffres avec docs/mesures/v0 et sort en erreur s'il y a une différence.

set -uo pipefail

if [ "$#" -gt 0 ]; then scripts=("$@"); else scripts=(scripts/analyse-*.sh); fi

# Poste vierge : sans SONAR_TOKEN, SonarQube est préparé ici (profil d'équipe, jeton en mémoire, analyses v0).
if [ -z "${SONAR_TOKEN:-}" ]; then
  SONAR_TOKEN="$(bash <(tr -d '\r' < scripts/preparer-sonarqube.sh))" || { echo "Préparation de SonarQube en échec"; exit 1; }
  export SONAR_TOKEN
fi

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
