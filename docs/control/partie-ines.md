# Phase Control : partie d'Ines Cherif (actions 11, 12, 14, 19, 21, 24, 25)

La phase Control doit rendre l'amélioration irréversible : un verrou qui empêche le retour en arrière, puis une
re-mesure avec les mêmes outils que v0. Cette partie couvre les mesures et les mécanismes d'Ines.

**Commit mesuré : `afa786e` (develop), avant le tag `v1-final`, avec l'accord de l'enseignante.** Toutes les
actions d'Ines sont fusionnées dans ce commit (PR #26 à #31, #33, #34). Les actions des autres membres ne le sont pas
encore : leur effet sera visible dans la mesure de toute l'équipe, au push du tag `v1-final` (même workflow).

## 1. Ce qui empêche le retour en arrière (côté DevOps, §5.1)

| Verrou | Où | Ce qu'il bloque |
|---|---|---|
| Pipeline `ci` en stages (build, tests, couverture, analyse, artefact) | `.github/workflows/ci.yml` (action 14) | un test unitaire ou d'intégration en échec fait échouer le pipeline |
| Seuil de couverture JaCoCo du package `services` (≥ 60 % des lignes) | `api/pom.xml`, `jacoco:check@seuil-services` (action 12) | une baisse de couverture sous le seuil du contrat |
| Quality Gate DomiAffaire, attendu par l'analyse (`sonar.qualitygate.wait`) | `qualite/quality-gate.json`, `scripts/ci-sonarqube.sh` (actions 19, 21) | une nouvelle vulnérabilité (note de sécurité du nouveau code moins bonne que A) |
| Contrôle ISO/IEC 5055 base -> PR | `scripts/sonar_ci.py iso-ecart` (action 19) | toute nouvelle occurrence en Maintenabilité ou en Sécurité |
| Tests S1 (4 cas) et S2 (13 routes) | `api/src/test/.../mesures/*IT.java` (action 11) | le retour d'une lecture ou d'une modification interdite |
| Revues de sécurité écrites dans le dépôt | `qualite/revues-securite.json` (action 24) | une alerte acceptée sans justification relue en PR |

Les deux pipelines demandés sont dans `docs/improve/captures/` : `01-pipeline-vert.png` (run 49015729223) et
`02-pipeline-rouge.png` (run 49016520908, PR #32 fermée sans fusion : ISO Sécurité 2 -> 3 et Maintenabilité
2 -> 3, pipeline rouge).

**Reste à faire par l'administrateur du dépôt (Wassim).** Les règles des branches `develop` et `main` demandent une
PR relue, mais pas encore un pipeline vert. Tant que les jobs de `ci` ne sont pas des « required status checks »,
une PR rouge peut encore être fusionnée : la règle « fusion refusée si un seuil est franchi » (§5.1) n'est pas
complète. Il faut ajouter les 8 jobs du pipeline `ci` comme contrôles obligatoires dans les 2 règles.

## 2. Re-mesure v1 (côté Qualité, §5.2)

**Mêmes outils et mêmes réglages que v0.** SonarQube 26.10.0.133078, profil DomiAffaire restauré depuis
`docs/mesures/v0/sonarqube`, même plugin Maven et même image du scanner (versions lues dans
`scripts/preparer-sonarqube.sh`), code pris par `git archive` comme en v0, outil sonarqube-iso5055 au commit `eeeb61f`
et même correction de comptage (`scripts/iso5055_compter.py`). Une seule différence, voulue : les revues de sécurité
du dépôt sont appliquées (c'est le résultat de l'action 24).

**Comment la rejouer.** Workflow `mesure-v1` (`.github/workflows/mesure-v1.yml`, run 49049519894 pour ces
chiffres), ou en local : `MESURE_V1_AVANT_TAG=1 REF=afa786e bash scripts/mesure-v1-ines.sh`. Le tableau est écrit par
`scripts/mesure_v1_resume.py`, qui relit les valeurs v0 dans `docs/mesures/v0` : aucun chiffre n'est recopié à la
main. Fichiers bruts : `docs/mesures/v1/` (tableau : `resume-ines-v1.md`).

| Mesure | v0 | v1 (`afa786e`) | Cible du contrat | Atteinte ? |
|---|---|---|---|---|
| M5 tests unitaires | 0 | 19 | ≥ 5 | oui |
| M5 tests d'intégration (parcours) | 0 | 15 | ≥ 2 | oui |
| M5 tests en échec | - | 0 | 0 | oui |
| M5 couverture des lignes, package `services` | 0 % (0 / 1 202) | 82,7 % (994 / 1 202) | ≥ 60 % | oui |
| M5 couverture des lignes, API entière (information) | 0 % (0 / 2 605) | 60,0 % (1 584 / 2 640) | - | - |
| S1 lectures interdites refusées | 0 / 4 | 4 / 4 | 4 / 4 | oui |
| S2 modifications interdites refusées | 0 / 13 | 13 / 13 | 13 / 13 | oui |
| S1 vulnérabilités SonarQube, API | 4 (note D) | 2 (note B) | 0 | **non**, voir 2.1 |
| S1 vulnérabilités SonarQube, client hors thème `src/assets` | 3 | 2 | 0 | **non**, voir 2.1 |
| S1 vulnérabilités SonarQube, thème `src/assets` (à part) | 3 | 3 | - | - |
| ISO 5055 Sécurité, API / client (occurrences) | 2 / 17 | 2 / 17 | 0 nouvelle | oui |
| ISO 5055 Maintenabilité, API / client (occurrences) | 2 / 0 | 2 / 0 | 0 nouvelle | oui |
| ISO 5055 Fiabilité, API (information) | 46 | 45 | - | voir 2.2 |

### 2.1 Pourquoi S1 SonarQube n'est pas à 0

- **Ce que les actions d'Ines ont retiré :** `java:S5122` (CORS ouvert à toutes les origines), `java:S4502` (CSRF :
  acceptée avec sa justification écrite, API sans session et jeton JWT dans l'en-tête) et `typescript:S2245`
  (`Math.random` dans `categories.component.ts`). API 4 -> 2, client hors thème 3 -> 2.
- **Ce qui reste n'appartient pas aux actions d'Ines.** API : 2 × `java:S4507` (`printStackTrace`,
  `ReservationServiceImpl.java` lignes 130 et 154), action 4 (Firas). Client : 2 × `typescript:S6268`
  (`bypassSecurityTrustHtml`), action 10 (Wassim). La cible sera atteinte quand ces 2 actions seront fusionnées. La
  mesure au tag `v1-final` le montrera, avec le même workflow.
- **Thème `src/assets` (3 × `javascript:S2245` dans `chart.js` et `helper.js`)** : code tiers du modèle Midone, compté
  à part comme prévu par l'action 24. La note de sécurité du client reste E : elle compte tout le projet, thème
  compris, et les 2 `typescript:S6268` sont encore là.

### 2.2 Fiabilité ISO de l'API : 45 n'est pas une amélioration

L'occurrence en moins est `java:S3655` à la ligne 366 de `DomiAffaireServiceImpl.java`. Le rapport v0
(`docs/mesures/v0/iso5055/iso5055-v0.md`) montre déjà que cette occurrence apparaît dans une analyse et pas dans
l'autre (45 le 7 décembre, 46 au rejeu sur poste vierge). Les 9 autres `java:S3655` et les 36 `java:S2259` sont
toujours là. La Fiabilité reste une information : elle ne fait pas partie des caractéristiques du contrat.

### 2.3 ISO 5055 : le contrôle, pas encore la baisse

La cible des actions 19 et 21 était de **ne plus rien ajouter** : 0 nouvelle occurrence en Sécurité et en
Maintenabilité, contrôlé à chaque PR. Elle est atteinte, et le pipeline rouge de la PR #32 montre que le contrôle
bloque. Les occurrences restantes ne sont visées par aucune action d'Ines : 2 × `java:S2589` (CWE-570/571,
comptées en Sécurité et en Maintenabilité) dans l'API, 15 × `typescript:S1874` (CWE-477, API dépréciées) et
2 × `typescript:S6268` (CWE-79, action 10) dans le client. Pour les faire baisser, il aurait fallu une action de
correction dédiée dans le plan.

## 3. Ce que la re-mesure a trouvé

En préparant la re-mesure, la revue CSRF (`java:S4502`) n'était **jamais appliquée** par le pipeline : SonarQube
donne le chemin `src/main/...` (depuis le dossier `api/`), le fichier de revues donne `api/src/main/...`, et la
comparaison ne trouvait rien. Le Quality Gate restait vert seulement parce qu'il porte sur le nouveau code. Corrigé
dans la PR #38 (comparaison sur la fin du chemin, et une ligne écrite quand aucune alerte ne correspond). Dans la
mesure v1 : « java:S4502 ... ligne 43 : acceptée ». C'est le rôle de la phase Control : une mesure rejouée avec
les mêmes outils a montré un écart entre ce que le pipeline disait faire et ce qu'il faisait.

## 4. Qualité en usage (action 25) : pas encore mesurée

Le protocole (`docs/improve/qualite-usage/protocole.md`) et le calcul (`scripts/qualite_usage.py` : U1, test t de
Welch unilatéral pour U2, SUS pour U3) sont prêts. Les sessions avec des participants (au moins 5 par version, v0
puis v1 sur le staging de l'action 16) n'ont pas encore eu lieu. Il n'y a donc **aucune valeur v1 pour U1, U2 et
U3**, et aucune n'est inventée ici.

## 5. Lignes pour `docs/tableau-de-bord.md` (§5.5)

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Fiabilité | Couverture des lignes, `services` (JaCoCo) | 0 % | 82,7 % | ≥ 60 % | Oui : 19 tests unitaires + 15 d'intégration (action 12) |
| Fiabilité | Tests (unitaires / intégration / en échec) | 0 / 0 / - | 19 / 15 / 0 | ≥ 5 / ≥ 2 / 0 | Oui (action 12) |
| Sécurité | S1 lectures interdites refusées | 0 / 4 | 4 / 4 | 4 / 4 | Oui : contrôle du propriétaire, lectures publiques fermées (action 11) |
| Sécurité | S2 modifications interdites refusées | 0 / 13 | 13 / 13 | 13 / 13 | Oui : contrôle du propriétaire sur les 13 routes (action 11) |
| Sécurité | Vulnérabilités SonarQube (API ; client hors thème) | 4 ; 3 | 2 ; 2 | 0 | Non pour l'instant : les 4 restantes relèvent des actions 4 et 10, pas encore fusionnées (2.1) |
| Sécurité | ISO 5055 Sécurité, occurrences (API ; client) | 2 ; 17 | 2 ; 17 | 0 nouvelle | Oui : contrôle bloquant à chaque PR (actions 19, 21), prouvé par le pipeline rouge |
| Maintenabilité | ISO 5055 Maintenabilité, occurrences (API ; client) | 2 ; 0 | 2 ; 0 | 0 nouvelle | Oui (actions 19, 21) |
| Qualité en usage | U1, U2, U3 | U1 91 % ; U2, U3 sans valeur | non mesurée | U1 ≥ 78 % ; U2 pas de hausse ; U3 ≥ 68 | Non mesurée : sessions avec participants pas encore faites (action 25) |
