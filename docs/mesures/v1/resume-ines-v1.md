## Mesures v1 d'Ines : afa786e3daee03fb9beee72a21a8739c6b5afa7b (afa786e)

> Mesure v1 de la partie d'Ines sur afa786e3daee03fb9beee72a21a8739c6b5afa7b (afa786e), avant le tag v1-final, avec l'accord de l'enseignante : toutes les actions d'Ines sont fusionnées dans ce commit, celles des autres membres pas encore. Mêmes outils et réglages que v0.

| Mesure | v0 | v1 | Seuil | Verdict |
|---|---|---|---|---|
| M5 tests unitaires | 0 | 19 | ≥ 5 | atteint |
| M5 tests d'intégration (parcours) | 0 | 15 | ≥ 2 | atteint |
| M5 tests en échec (unitaires + intégration + S1/S2) | - | 0 | 0 | atteint |
| M5 couverture des lignes, package `services` | 0.0 % (0 / 1202) | 82.7 % (994 / 1202) | ≥ 60 % | atteint |
| M5 couverture des lignes, API entière (information) | 0.0 % (0 / 2605) | 60.0 % (1584 / 2640) | - | - |
| S1 lectures interdites refusées (4 cas) | 0 / 4 | 4 / 4 | 4 / 4 | atteint |
| S2 modifications interdites refusées (13 routes) | 0 / 13 | 13 / 13 | 13 / 13 | atteint |
| S1 vulnérabilités SonarQube api, hors thème `src/assets` | 4 | 2 | 0 | **non atteint** |
| S1 note de sécurité SonarQube api (information, thème compris) | D | B | - | - |
| S1 vulnérabilités SonarQube web, hors thème `src/assets` | 3 | 2 | 0 | **non atteint** |
| S1 vulnérabilités SonarQube web, thème `src/assets` (compté à part) | 3 | 3 | - | - |
| S1 note de sécurité SonarQube web (information, thème compris) | E | E | - | - |
| ISO 5055 api, Sécurité (occurrences) | 2 | 2 | ≤ 2 (0 nouvelle) | atteint |
| ISO 5055 api, Maintenabilité (occurrences) | 2 | 2 | ≤ 2 (0 nouvelle) | atteint |
| ISO 5055 api, Fiabilité (information) | 46 | 45 | - | - |
| ISO 5055 web, Sécurité (occurrences) | 17 | 17 | ≤ 17 (0 nouvelle) | atteint |
| ISO 5055 web, Maintenabilité (occurrences) | 0 | 0 | ≤ 0 (0 nouvelle) | atteint |
| ISO 5055 web, Fiabilité (information) | 0 | 0 | - | - |

Tests S1/S2 et témoin dans Failsafe : 19 (en échec : 0). Sources : docs/mesures/v0 (v0) et sorties de scripts/mesure-v1-ines.sh.
