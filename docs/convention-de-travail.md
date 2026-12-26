# Convention de travail et Definition of Done

## 1. Règles de l'équipe

État : *en place* = déjà appliquée ; *Improve* / *Control* = mise en place pendant cette phase.

| Règle | Défaut qu'elle corrige | Comment la faire respecter |
|---|---|---|
| `main` et `develop` protégées, fusion uniquement par PR avec pipeline vert | Pas de revue, les erreurs entrent directement | Réglage GitHub des branches : PR obligatoire, 1 approbation, 8 jobs du pipeline obligatoires (*en place*, action 13 ; voir §6) |
| Chaque PR est relue et commentée par un autre membre | Développeur seul | Approbation obligatoire d'un membre autre que le dernier à avoir poussé (*en place*, action 13) |
| Commits `feat:`, `fix:`, `refactor:`, `test:`, `ci:`, `docs:`, `chore:` | Historique illisible | Convention écrite, vérifiée en relecture (*en place*) |
| Aucun secret dans le dépôt, `.env` ignoré | Secrets en clair | Gitleaks dans le pipeline avec règle personnalisée + `.env.example` (*Improve*) |
| Fusion refusée si un seuil du contrat est franchi | Qualité qui régresse sans que personne ne le voie | Quality Gate bloquant : SonarQube, tests, scanners de sécurité (`npm audit`, Dependency-Check ou Trivy, Gitleaks) et contrôles CI personnalisés (*Control*) |
| Un seuil du contrat ne change que par un commit justifié | Seuils abaissés pour faire passer le pipeline | Commit `docs:` dont le message donne la justification, relu en PR (*en place*) |
| Chaque membre commite et relit depuis son propre compte, chaque jour | Travail concentré la veille, membre invisible | Lecture de l'historique (*en place*) |

## 2. Branches

| Branche | Rôle | Règle |
|---|---|---|
| `main` | Version stable | Protégée : fusion uniquement par PR depuis `develop` |
| `develop` | Intégration | Fusion par PR relue |
| `feature/<n° d'action>-<nom>` (ou `fix/`, `docs/`, `chore/`) | Une action du plan (`docs/analyze/chapitre-analyze.md`) | Créée depuis `develop` ; depuis la branche d'une PR pas encore fusionnée si elle en a besoin (PR « empilée », base = cette branche) |

## 3. Messages de commit

| Type | Usage | Exemple |
|---|---|---|
| `feat` | Nouvel outillage (jamais une fonctionnalité métier) | `feat: add health endpoint` |
| `fix` | Correction d'un défaut | `fix: remove hard-coded accountant code` |
| `refactor` | Refactoring sans changement de comportement | `refactor: split DomiAffaireServiceImpl` |
| `test` | Tests | `test: add unit tests for AuthServiceImpl` |
| `ci` | Pipeline | `ci: add SonarQube analysis` |
| `docs` | Documentation | `docs: add quality contract` |
| `chore` | Maintenance | `chore: add .env.example` |

## 4. Pull requests

- Une PR par tâche, vers `develop` (ou vers la branche de la PR dont elle dépend, puis GitHub la reporte sur `develop`).
- Au moins un relecteur, autre que l'auteur, qui approuve et laisse un commentaire écrit.
- Les 8 jobs du pipeline (`.github/workflows/ci.yml`) doivent être verts : build API et client, tests unitaires et d'intégration, couverture, analyse SonarQube de l'API et du client, publication.
- Quand `develop` avance, on fusionne `origin/develop` dans la branche (pas de `push --force` sur une branche partagée).

## 5. Definition of Done

| Critère | Pourquoi | Vérifié par |
|---|---|---|
| Code sur une branche `feature/*`, PR vers `develop` | Pas de modification directe | Protection de branche |
| PR relue par un autre membre | Cause racine : travail en solo | Revue GitHub |
| Pipeline vert (build, tests, analyse) | Aucun filet de sécurité à v0 | GitHub Actions |
| Quality Gate respecté | Les seuils du contrat doivent être tenus | SonarQube, tests, scanners de sécurité et contrôles CI personnalisés |
| Aucun secret ajouté | Règle DevSecOps | Gitleaks |
| Seuil modifié uniquement avec justification | Contrat de qualité versionné | Message de commit, revue |
| `docs/IA.md` mis à jour si l'IA a servi | Obligation du sujet | Revue |

## 6. Vérification du workflow (action 13)

Cible du plan d'action : **au moins 4 PR relues** et **0 push direct sur `main`**. Comptage fait sur l'historique Git
(`git log --first-parent`), le 14/12/2026 :

| Mesure | Commande | Valeur |
|---|---|---|
| Commits sur `main` depuis l'import initial | `git log origin/main --first-parent --oneline` | **0** (seul l'import `84216f3`) |
| Commits arrivés sur `develop` sans PR | commits de `git log origin/develop --first-parent` qui ne sont pas « Merge pull request » | **0** (hors import initial) |
| PR fusionnées dans `develop` | `git log origin/develop --first-parent --grep "Merge pull request"` | **36** (#1 à #39) |
| PR fusionnées par auteur de la branche | auteur du dernier commit de chaque PR | Ines 20, Wassim 9, Rihab 5, Firas 2 |

Réglages visibles sur les PR #40 à #44 : « Review required » (1 approbation par un membre
qui a les droits d'écriture, autre que le dernier à avoir poussé) et 8 checks marqués *Required*. Le bouton de fusion
reste bloqué tant que ces deux conditions ne sont pas remplies.

