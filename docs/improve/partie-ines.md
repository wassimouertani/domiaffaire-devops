# Phase Improve : partie d'Ines Cherif (actions 11, 12, 14, 19, 21, 24, 25)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`, section 7) et part d'un défaut mesuré en phase 2. Pour chaque action : le défaut,
ce qui a été fait côté DevOps et côté Qualité, et la preuve dans le dépôt. Une action = une branche `feature/*` = une PR
vers `develop`, relue et commentée par un autre membre.

| Action | Défaut mesuré (v0) | Cause | Branche et PR |
|---|---|---|---|
| 14 Pipeline CI | build de production en échec, aucune analyse automatique | Aucune CI (H12) | `feature/14-pipeline-ci`, #26 |
| 11 Contrôle du propriétaire | S1 0 / 4, S2 0 / 13 | Pas de tests de sécurité (H3, H10) | `feature/11-controle-proprietaire`, #27 |
| 12 Tests et couverture | M5 : 0 test, 0 % sur `services` | Vérification manuelle seulement (H3) | `feature/12-tests-jacoco`, #28 |
| 19 et 21 Quality Gate bloquant et ISO 5055 | aucun seuil appliqué ; ISO 5055 mesuré à la main | Aucun seuil (H13), aucun contrôle automatique | `feature/19-21-quality-gate-iso`, #29 |
| 24 Configuration de sécurité | java:S5122, java:S4502, typescript:S2245 | Aucune analyse de sécurité automatique | `feature/24-config-securite`, #30 |
| 25 Qualité en usage | U1 91 %, U2 et U3 sans valeur v0 | Pas d'environnement stable (H7) | `feature/25-qualite-usage`, #31 |

## Action 14 : le pipeline d'intégration continue (§4.3)

**DevOps.** `.github/workflows/ci.yml` (GitHub Actions) se déclenche à chaque push sur `develop` et `main` et à chaque
pull request. Il est en stages liés par `needs`, avec des jobs nommés :

| Stage | Jobs | Ce qui fait échouer le pipeline |
|---|---|---|
| 1. Build | `Build : API (Maven)`, `Build : client web (Angular)` | erreur de compilation |
| 2. Tests | `Tests : unitaires (Surefire)` puis `Tests : intégration (Failsafe, MongoDB en conteneur)` | un test en échec |
| 3. Couverture | `Couverture : JaCoCo (unitaires + intégration)` | `services` sous 60 % des lignes (action 12) |
| 4. Analyse statique | `Analyse : SonarQube API + ISO 5055`, `Analyse : SonarQube client + ISO 5055` | Quality Gate rouge ou nouvelle occurrence ISO 5055 (actions 19 et 21) |
| 5. Publication | `Publication : artefact de build` | artefact `domiaffaire-<commit>` (jar de l'API + client web) |

Le build de production du client échoue encore à v0 (3 budgets de style, action 8 de Firas) : le pipeline l'affiche
en avertissement jusqu'à la fusion de l'action 8. La clé JWT des tests est créée au hasard dans chaque job, masquée
dans les journaux, jamais écrite dans le dépôt.

**Qualité.** Un test en échec fait échouer le pipeline (Surefire, `testFailureIgnore=false` par défaut, [SUREFIRE]).
La couverture est publiée dans le résumé de chaque pipeline et en artefact (`couverture-jacoco`).

## Action 11 : le contrôle du propriétaire (S1, S2)

**Qualité (Sécurité).** Le rôle ne suffisait pas : un client pouvait modifier les données d'un autre client.
Un seul composant, `ControleProprietaire`, vérifie que l'utilisateur connecté est le propriétaire de la ressource
(OWASP API1:2023, ASVS 8.2.2) ; sinon la réponse est 403. Il est appelé sur les 13 routes de S2.
Pour S1 : les 2 lectures publiques des comptes (`/api/auth/clients`, `/api/auth/{email}`, non utilisées par le client
web) sont retirées, `GET /api/clients/{email}` est limité au client lui-même, et le hash du mot de passe n'est plus
jamais renvoyé (entité `User` et `UserDTO`).

**DevOps.** Les tests S1 et S2 de la phase 2 sont devenus des tests d'intégration du pipeline : ils vérifient
maintenant la cible du contrat (4 / 4 et 13 / 13 refusés). Une régression fait échouer le pipeline.

## Action 12 : tests et couverture (M5, §4.2)

**Qualité (Testabilité).**
- 19 tests unitaires (JUnit 5, Mockito, sans base) sur les points chauds de l'Analyze : l'échéancier
  (`DeadlineServiceImpl`) et la classe « fourre-tout » (`DomiAffaireServiceImpl`) ;
- tests d'intégration (contexte Spring complet + MongoDB 6.0 en conteneur) : `ContexteApplicationIT` (le contexte
  démarre), `ParcoursServicesIT` et `ParcoursAdministrationIT` (parcours métier de bout en bout), en plus de S1, S2 et
  du témoin.

Couverture mesurée par le pipeline (JaCoCo 0.8.11, unitaires + intégration) : **package `services` 82,7 %**
(994 / 1 202 lignes, v0 : 0 %), API entière 60,8 % (1 585 / 2 605). Cible du contrat : ≥ 60 % sur `services` [GOOGLE].

**DevOps.** `jacoco:check` (règle `seuil-services`) fait échouer le pipeline sous 60 %.

## Actions 19 et 21 : Quality Gate bloquant et ISO 5055 (§5.1)

**DevOps (Infrastructure as Code).** SonarQube 26.10.0.133078, la même version que les mesures v0, tourne comme service
du job. Rien n'est réglé à la main : `scripts/ci-sonarqube.sh` prépare le serveur neuf (`scripts/preparer-sonarqube.sh`
avec `SANS_V0=1`), restaure le profil DomiAffaire de la phase 2, crée le Quality Gate depuis
`qualite/quality-gate.json` et applique les revues de sécurité de `qualite/revues-securite.json`.
SonarQube ajoute ses propres conditions à un Quality Gate neuf (couverture du nouveau code ≥ 80 %, duplication ≤ 3 %,
hotspots revus à 100 %, 0 nouveau problème) : le pipeline les retire, pour que le Quality Gate appliqué soit exactement
celui du fichier, donc du contrat qualité (§5.1 : « pas ceux par défaut de l'outil »).
Le pipeline analyse la base puis le code de la PR : les conditions portent sur ce que la PR a changé.

**Action 21 : bloquant.** L'analyse attend le résultat du Quality Gate (`sonar.qualitygate.wait=true`), puis les
revues de sécurité sont appliquées et le verdict final est relu (`scripts/sonar_ci.py statut`) : s'il est rouge, le
job affiche les conditions en échec et les problèmes du nouveau code, puis échoue, donc le pipeline échoue. Pour que
la fusion soit refusée, les jobs du workflow `ci` doivent être déclarés « status checks » obligatoires dans les règles
de `develop` et `main` (réglage d'administrateur du dépôt, demandé à Wassim).

**Action 19 : ISO 5055.** Après chaque analyse, le pipeline produit le rapport ISO 5055 (outil `sonarqube-iso5055`,
commit `eeeb61f`, puis `scripts/iso5055_compter.py`, comme en phase 2) et le publie en artefact
(`rapport-sonarqube-iso5055-api`, `rapport-sonarqube-iso5055-web`). Puis `scripts/sonar_ci.py iso-ecart` compare la
base et la PR : **une occurrence de plus en Maintenabilité ou en Sécurité fait échouer le pipeline** (clause 9 : la
mesure est un nombre d'occurrences). La Fiabilité est affichée pour information, comme dans le plan d'action.

## Action 24 : configuration de sécurité (S1)

**Qualité (Sécurité).**
- CORS (java:S5122) : seulement l'adresse du client web, variable `CORS_ORIGIN` (défaut `http://localhost:4200`).
- CSRF (java:S4502) : gardé désactivé, justifié par écrit dans `qualite/revues-securite.json` : API sans session,
  jeton JWT dans l'en-tête `Authorization`, jamais dans un cookie.
- `Math.random` (typescript:S2245) : remplacé par `crypto.getRandomValues` (mélange de Fisher-Yates).

**DevOps.** Configuration externalisée en variable d'environnement (`.env.example`, §4.4) ; la revue CSRF est
appliquée par le pipeline, et par la re-mesure v1 avec le même fichier.

## Action 25 : qualité en usage (U1, U2, U3)

**Qualité.** Protocole des sessions (`docs/improve/qualite-usage/protocole.md`) et calcul
(`scripts/qualite_usage.py` : U1, score SUS, tests t de Welch unilatéraux, α = 0,05).
**DevOps.** Les deux environnements de mesure sont décrits en code : v0 = `docker compose up --build` (tag
`v0-baseline`), v1 = staging de l'action 16. Résultats : `docs/improve/partie-wassim.md`, action 25.

## Preuves

- Pipelines : onglet Actions du dépôt, workflow `ci` (un pipeline par PR).
- Pipeline vert et pipeline rouge provoqué (§5.1), dans `docs/improve/captures/` :

| Capture | Ce qu'elle montre | Source |
|---|---|---|
| `01-pipeline-vert.png` | les 8 jobs verts, dans l'ordre des stages | run 49015729223 (PR #29) |
| `02-pipeline-rouge.png` | « Analyse : SonarQube API » en échec, publication non lancée | run 49016520908 (PR #32, fermée sans fusion) |
| `03-iso5055-ecart-vert.png` | écart ISO base / PR : +0 partout | artefacts `rapport-sonarqube-iso5055-*` du run 49015729223 |
| `04-iso5055-ecart-rouge.png` | Security 2 → 3 et Maintainability 2 → 3 sur l'API, donc échec | artefacts du run 49016520908 |
| `05-couverture-api.png` | rapport JaCoCo de l'API (unitaires + intégration) | artefact `couverture-jacoco` du run 49015662908 (PR #28) |
| `06-couverture-services.png` | paquet `services` : 1 202 lignes, 208 non couvertes, soit 82,7 % (seuil 60 %) | même artefact |

Le résumé d'un job GitHub n'est visible qu'avec un compte connecté : les captures 03 et 04 reprennent donc le texte
des fichiers `iso5055-*-ecart.txt` des artefacts, le même texte que le pipeline écrit dans son résumé.
Sur les captures 01 et 02, l'erreur « Artifact not found: tests-unitaires » vient de ce que ces branches n'ont pas
encore les tests unitaires de la PR #28 (le téléchargement est non bloquant) ; elle disparaît dès que #28 est
fusionnée (aucune erreur sur le run 49015662908).
