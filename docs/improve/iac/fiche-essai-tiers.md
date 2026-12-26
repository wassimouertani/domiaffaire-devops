# Action 26 : essai de reconstruction par un tiers (fiche à remplir pendant l'essai)

**Critère de l'énoncé (§4.6) :** un tiers reconstruit l'environnement d'exécution et l'environnement de mesure **sans
poser de question**. Cible : **0 question**.

**Règles de l'essai.**
- Le tiers est un autre membre de l'équipe, sur son propre PC : **Wassim**. Il utilise la branche de la PR
  `feature/26-iac`, **avant sa fusion** : les corrections entrent dans la même PR.
- **Écart à noter :** Wassim connaissait déjà l'environnement Docker de v0 (il l'a mis en place à la phase Measure :
  `compose.yaml`, service `analyse`, voir `docs/IA.md`, 08/12/2026). Ce n'est donc pas un tiers qui découvre
  l'environnement : même réussi, l'essai ne prouve pas que le guide suffit à quelqu'un qui ne le connaît pas.
- Il ne lit que `infra/README.md`. Firas observe et note, sans aider. Une question posée est notée telle quelle, puis
  Firas y répond (l'essai continue).
- Avant de commencer : aucun dossier `domiaffaire-devops` et aucune image DomiAffaire sur le poste
  (`docker images | grep domiaffaire` ne renvoie rien).
- Chaque sortie de commande est copiée dans `docs/improve/captures/firas/26-<n°>-<étape>.txt`, sans secret.

## Poste

| Champ | Valeur |
|---|---|
| Tiers | Wassim Ouertani |
| Date | RESULTATS_TIERS |
| Système, mémoire | RESULTATS_TIERS |
| Terminal | d'abord le terminal MSYS2 UCRT64, puis Git Bash (celui que demande `infra/README.md`, « Prérequis ») |
| `docker compose version` | RESULTATS_TIERS |
| `git --version` | RESULTATS_TIERS |
| Branche et commit essayés (`git log -1 --oneline`) | `feature/26-iac`, `bb037a5` |
| Images DomiAffaire avant l'essai | RESULTATS_TIERS |

## Étapes

| N° | Étape (`infra/README.md`) | Début | Fin | Résultat attendu obtenu ? | Preuve |
|---|---|---|---|---|---|
| 1 | Clone (`git clone`, `cd`) | RESULTATS_TIERS | RESULTATS_TIERS | oui : étape réussie | RESULTATS_TIERS |
| 2 | `bash infra/provisionner.sh actuelle` | RESULTATS_TIERS | RESULTATS_TIERS | « Smoke test réussi : 4 contrôles sur 4 » : RESULTATS_TIERS | `26-2-actuelle.txt` |
| 3 | Inscription et connexion dans le navigateur | RESULTATS_TIERS | RESULTATS_TIERS | profil avec nom et prénom : RESULTATS_TIERS | capture `26-3-connexion.png` |
| 4 | `bash infra/provisionner.sh actuelle --arret`, puis relance : compte toujours là | RESULTATS_TIERS | RESULTATS_TIERS | RESULTATS_TIERS | `26-4-arret-relance.txt` |
| 5 | `bash infra/provisionner.sh v0` | RESULTATS_TIERS | RESULTATS_TIERS | packs 200 et `<app-root>` : RESULTATS_TIERS | `26-5-v0.txt` |
| 6 | `bash infra/provisionner.sh mesure` (mot de passe SonarQube choisi par le tiers) | RESULTATS_TIERS | RESULTATS_TIERS | « docs/mesures inchangé » ; lignes « DIFFÉRENT » : RESULTATS_TIERS | `26-6-mesure.txt` |
| 7 | `bash infra/provisionner.sh mesure --arret` | RESULTATS_TIERS | RESULTATS_TIERS | RESULTATS_TIERS | `26-7-arret.txt` |

Les fichiers de preuve des étapes 2 à 7 seront ajoutés avec les sorties de Wassim.

## Questions posées

| N° | Étape | Question (texte exact) | Réponse de Firas | Correction faite (fichier, commit) |
|---|---|---|---|---|
| RESULTATS_TIERS | | | | |

## Blocages et corrections

| Étape | Ce qui a bloqué (message exact) | Correction (`infra/README.md` ou `infra/provisionner.sh`, commit) |
|---|---|---|
| RESULTATS_TIERS | | |

## Bilan

| Mesure | Valeur | Cible |
|---|---|---|
| Questions posées | RESULTATS_TIERS | 0 |
| Étapes réussies | 1 / 7 pour l'instant (étape 1) ; étapes 2 à 7 : RESULTATS_TIERS | 7 / 7 |
| Durée totale | RESULTATS_TIERS | — |
| Critère atteint ? (0 question et 7 étapes réussies) | pas encore établi : essai en cours | oui |
