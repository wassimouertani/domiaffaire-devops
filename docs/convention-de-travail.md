# Convention de travail et Definition of Done

## 1. Règles de l'équipe

État : *en place* = déjà appliquée ; *Improve* / *Control* = mise en place pendant cette phase.

| Règle | Défaut qu'elle corrige | Comment la faire respecter |
|---|---|---|
| `main` protégée, fusion uniquement par PR avec pipeline vert | Pas de revue, les erreurs entrent directement | Réglage GitHub « Branch protection rules » (*Improve*) |
| Chaque PR est relue et commentée par un autre membre | Développeur seul | Relecteur obligatoire sur la PR (*en place*, rendu obligatoire par la protection de branche en *Improve*) |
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
| `feature/<action>` (ou `refactor/`, `docs/`) | Une tâche | Créée depuis `develop` |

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

- Une PR par tâche, vers `develop`.
- Au moins un relecteur, autre que l'auteur, qui laisse un commentaire écrit.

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
