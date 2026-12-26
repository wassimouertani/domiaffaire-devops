# Action 26 : essai de reconstruction par un tiers (fiche à remplir pendant l'essai)

**Critère de l'énoncé (§4.6) :** un tiers reconstruit l'environnement d'exécution et l'environnement de mesure **sans
poser de question**. Cible : **0 question**.

**Règles de l'essai.**
- Le tiers est Rihab ou Ines, sur son propre PC. Il utilise la branche de la PR `feature/26-iac`, **avant sa fusion** :
  les corrections entrent dans la même PR.
- Il ne lit que `infra/README.md`. Firas observe et note, sans aider. Une question posée est notée telle quelle, puis
  Firas y répond (l'essai continue).
- Avant de commencer : aucun dossier `domiaffaire-devops` et aucune image DomiAffaire sur le poste
  (`docker images | grep domiaffaire` ne renvoie rien).
- Chaque sortie de commande est copiée dans `docs/improve/captures/firas/26-<n°>-<étape>.txt`, sans secret.

## Poste

| Champ | Valeur |
|---|---|
| Tiers | |
| Date | |
| Système, mémoire | |
| `docker compose version` | |
| `git --version` | |
| Branche et commit essayés (`git log -1 --oneline`) | |
| Images DomiAffaire avant l'essai | |

## Étapes

| N° | Étape (`infra/README.md`) | Début | Fin | Résultat attendu obtenu ? | Preuve |
|---|---|---|---|---|---|
| 1 | Clone (`git clone`, `cd`) | | | | |
| 2 | `bash infra/provisionner.sh actuelle` | | | « Smoke test réussi : 4 contrôles sur 4 » : | `26-2-actuelle.txt` |
| 3 | Inscription et connexion dans le navigateur | | | profil avec nom et prénom : | capture `26-3-connexion.png` |
| 4 | `bash infra/provisionner.sh actuelle --arret`, puis relance : compte toujours là | | | | `26-4-arret-relance.txt` |
| 5 | `bash infra/provisionner.sh v0` | | | packs 200 et `<app-root>` : | `26-5-v0.txt` |
| 6 | `bash infra/provisionner.sh mesure` (mot de passe SonarQube choisi par le tiers) | | | « docs/mesures inchangé » ; lignes « DIFFÉRENT » : | `26-6-mesure.txt` |
| 7 | `bash infra/provisionner.sh mesure --arret` | | | | `26-7-arret.txt` |

## Questions posées

| N° | Étape | Question (texte exact) | Réponse de Firas | Correction faite (fichier, commit) |
|---|---|---|---|---|
| | | | | |

## Blocages et corrections

| Étape | Ce qui a bloqué (message exact) | Correction (`infra/README.md` ou `infra/provisionner.sh`, commit) |
|---|---|---|
| | | |

## Bilan

| Mesure | Valeur | Cible |
|---|---|---|
| Questions posées | | 0 |
| Étapes réussies | / 7 | 7 / 7 |
| Durée totale | | — |
| Critère atteint ? (0 question et 7 étapes réussies) | | oui |
