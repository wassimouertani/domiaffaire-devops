# Phase Control : partie d'Ines Cherif (actions 11, 12, 14, 19, 21, 24, 25)

La phase Control doit rendre l'amélioration irréversible : un verrou qui empêche le retour en arrière, puis une
re-mesure avec les mêmes outils que v0. Cette partie couvre les mesures et les mécanismes d'Ines.

**Commit mesuré : le tag `v1-final` (`a9c3044`), le 26/12/2026**, workflow `mesure-v1`, run
[52025224059](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52025224059). Ce commit contient les actions de toute l'équipe. Une première mesure avait été faite sur
`afa786e` (run 49049519894), avec les seules actions d'Ines. Elle reste citée quand elle aide à comprendre qui a corrigé quoi.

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

**Fusion refusée si un seuil est franchi (§5.1).** Les règles des branches `develop` et `main` demandent une PR relue et
10 contrôles verts : les 8 jobs du pipeline `ci` et les 2 jobs de sécurité. Une PR rouge ne peut donc pas être fusionnée.

## 2. Re-mesure v1 (côté Qualité, §5.2)

**Mêmes outils et mêmes réglages que v0.** SonarQube 26.10.0.133078, profil DomiAffaire restauré depuis
`docs/mesures/v0/sonarqube`, même plugin Maven et même image du scanner (versions lues dans
`scripts/preparer-sonarqube.sh`), code pris par `git archive` comme en v0, outil sonarqube-iso5055 au commit `eeeb61f`
et même correction de comptage (`scripts/iso5055_compter.py`). Une seule différence, voulue : les revues de sécurité
du dépôt sont appliquées (c'est le résultat de l'action 24).

**Comment la rejouer.** Workflow `mesure-v1` (`.github/workflows/mesure-v1.yml`, run 52025224059 pour ces
chiffres), ou en local : `bash scripts/mesure-v1-ines.sh`. Le tableau est écrit par
`scripts/mesure_v1_resume.py`, qui relit les valeurs v0 dans `docs/mesures/v0` : aucun chiffre n'est recopié à la
main. Fichiers bruts : `docs/mesures/v1/` (tableau : `resume-ines-v1.md`).

| Mesure | v0 | v1 (`v1-final`) | Cible du contrat | Atteinte ? |
|---|---|---|---|---|
| M5 tests unitaires | 0 | 226 | ≥ 5 | oui |
| M5 tests d'intégration (parcours) | 0 | 22 | ≥ 2 | oui |
| M5 tests en échec | - | 0 | 0 | oui |
| M5 couverture des lignes, package `services` | 0 % (0 / 1 202) | 90,4 % (629 / 696) | ≥ 60 % | oui |
| M5 couverture des lignes, API entière (information) | 0 % (0 / 2 605) | 89,6 % (1 167 / 1 302) | - | - |
| S1 lectures interdites refusées | 0 / 4 | 4 / 4 | 4 / 4 | oui |
| S2 modifications interdites refusées | 0 / 13 | 13 / 13 | 13 / 13 | oui |
| S1 vulnérabilités SonarQube, API | 4 (note D) | 0 (note A) | 0 | oui |
| S1 vulnérabilités SonarQube, client hors thème `src/assets` | 3 | 0 | 0 | oui |
| S1 vulnérabilités SonarQube, thème `src/assets` (à part) | 3 | 3 | - | voir 2.1 |
| ISO 5055 Sécurité, API / client (occurrences) | 2 / 17 | 0 / 15 | 0 nouvelle | oui |
| ISO 5055 Maintenabilité, API / client (occurrences) | 2 / 0 | 0 / 0 | 0 nouvelle | oui |
| ISO 5055 Fiabilité, API (information) | 46 | 2 | - | voir 2.2 |

### 2.1 Vulnérabilités SonarQube : la cible est atteinte par toute l'équipe

- **Actions d'Ines :** `java:S5122` (CORS ouvert à toutes les origines), `java:S4502` (CSRF : acceptée avec sa
  justification écrite, API sans session et jeton JWT dans l'en-tête) et `typescript:S2245` (`Math.random` dans
  `categories.component.ts`). Sur `afa786e`, il restait 2 vulnérabilités dans l'API et 2 dans le client.
- **Actions des autres membres :** les 2 `java:S4507` (`printStackTrace`) ont disparu avec le découpage du service
  (action 7), et les 2 `typescript:S6268` (`bypassSecurityTrustHtml`) avec l'action 10. Le total est maintenant de 0.
- **Thème `src/assets` :** les 3 `javascript:S2245` sont toujours là. C'est du code tiers du modèle Midone, compté à part
  comme prévu par l'action 24. À cause d'elles, la note de sécurité du client passe de E à C, et pas à A.

### 2.2 Fiabilité ISO de l'API : 46 → 2

Sur `afa786e`, le nombre était encore de 45 : la baisse vient donc des actions fusionnées ensuite. À v0, les occurrences
étaient dans `AdminController` (30), `DomiAffaireServiceImpl` (10) et `AccountantController` (6), trois classes reprises par
les actions 20 et 7. Il reste 2 `java:S2259` (CWE-476, risque de `NullPointerException`), dans `DeadlineServiceImpl` ligne 126
et `UtilisateurConnecte` ligne 19.

La Fiabilité reste une information : elle ne fait pas partie des caractéristiques du contrat. Le nombre de v0 varie de
quelques unités d'une analyse à l'autre (`docs/mesures/v0/iso5055/iso5055-v0.md`), ce qui n'explique pas une telle baisse.

### 2.3 ISO 5055 : le contrôle, puis la baisse

La cible des actions 19 et 21 était de **ne plus rien ajouter** : 0 nouvelle occurrence en Sécurité et en
Maintenabilité, contrôlé à chaque PR. Elle est atteinte, et le pipeline rouge de la PR #32 montre que le contrôle
bloque. Au tag, le total a même baissé : les 2 `java:S2589` de l'API et les 2 `typescript:S6268` du client ont disparu.
Il reste 15 `typescript:S1874` dans le client (CWE-477, fonctions dépréciées). Aucune action du plan ne les visait : il
faudrait les traiter avec la mise à jour d'Angular.

## 3. Ce que la re-mesure a trouvé

En préparant la re-mesure, la revue CSRF (`java:S4502`) n'était **jamais appliquée** par le pipeline : SonarQube
donne le chemin `src/main/...` (depuis le dossier `api/`), le fichier de revues donne `api/src/main/...`, et la
comparaison ne trouvait rien. Le Quality Gate restait vert seulement parce qu'il porte sur le nouveau code. Corrigé
dans la PR #38 (comparaison sur la fin du chemin, et une ligne écrite quand aucune alerte ne correspond). Dans la
mesure v1 : « java:S4502 ... ligne 43 : acceptée ». C'est le rôle de la phase Control : une mesure rejouée avec
les mêmes outils a montré un écart entre ce que le pipeline disait faire et ce qu'il faisait.

## 4. Qualité en usage (action 25)

Le protocole et le calcul (`scripts/qualite_usage.py` : U1, test t de Welch unilatéral pour U2, SUS pour U3) viennent de
cette partie. Les réponses ont été recueillies par Wassim le 26/12/2026 : 6 pour v0 et 5 pour v1.

| Mesure | v0 | v1 | Cible | Atteinte ? |
|---|---|---|---|---|
| U1 tâches réussies sans aide | 94,4 % (17 / 18) | 93,3 % (14 / 15) | ≥ 78 % | oui |
| U2 temps de C2, moyenne géométrique | 138 s | 163 s | pas de hausse significative | oui (p = 0,40), à confirmer |
| U3 score SUS moyen | 53,3 | 64,0 | ≥ 68 | **non** |

Ces chiffres sont fragiles : peu de réponses, 7 temps utilisables, aucune fiche d'observateur, et 2 réponses identiques.
Les limites sont détaillées dans `docs/improve/partie-wassim.md` (action 25). On ne peut pas dire que l'usage s'est amélioré :
l'écart entre v0 et v1 peut venir du hasard.

## 5. Lignes pour `docs/tableau-de-bord.md` (§5.5)

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Fiabilité | Couverture des lignes, `services` (JaCoCo) | 0 % | 90,4 % | ≥ 60 % | Oui : tests de l'action 12, puis tests ajoutés avec chaque changement ; seuil bloquant |
| Fiabilité | Tests (unitaires / intégration / en échec) | 0 / 0 / - | 226 / 22 / 0 | ≥ 5 / ≥ 2 / 0 | Oui (action 12, puis toute l'équipe) |
| Sécurité | S1 lectures interdites refusées | 0 / 4 | 4 / 4 | 4 / 4 | Oui : contrôle du propriétaire, lectures publiques fermées (action 11) |
| Sécurité | S2 modifications interdites refusées | 0 / 13 | 13 / 13 | 13 / 13 | Oui : contrôle du propriétaire sur les 13 routes (action 11) |
| Sécurité | Vulnérabilités SonarQube (API ; client hors thème) | 4 ; 3 | 0 ; 0 | 0 | Oui (actions 7, 10 et 24) ; 3 alertes restent dans le thème, code tiers compté à part (2.1) |
| Sécurité | ISO 5055 Sécurité, occurrences (API ; client) | 2 ; 17 | 0 ; 15 | 0 nouvelle | Oui : contrôle bloquant à chaque PR (actions 19, 21), prouvé par le pipeline rouge |
| Maintenabilité | ISO 5055 Maintenabilité, occurrences (API ; client) | 2 ; 0 | 0 ; 0 | 0 nouvelle | Oui (actions 19, 21) |
| Qualité en usage | U1, U2, U3 | 94,4 % ; 138 s ; 53,3 | 93,3 % ; 163 s ; 64,0 | U1 ≥ 78 % ; U2 pas de hausse ; U3 ≥ 68 | U1 et U2 oui, U3 non ; peu de réponses (4). Lignes détaillées dans la partie de Wassim |
