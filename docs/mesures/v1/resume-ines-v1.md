## Mesures v1 d'Ines : v1-final (a9c3044)

| Mesure | v0 | v1 | Seuil | Verdict |
|---|---|---|---|---|
| M5 tests unitaires | 0 | 226 | ≥ 5 | atteint |
| M5 tests d'intégration (parcours) | 0 | 22 | ≥ 2 | atteint |
| M5 tests en échec (unitaires + intégration + S1/S2) | - | 0 | 0 | atteint |
| M5 couverture des lignes, package `services` | 0.0 % (0 / 1202) | 90.4 % (629 / 696) | ≥ 60 % | atteint |
| M5 couverture des lignes, API entière (information) | 0.0 % (0 / 2605) | 89.6 % (1167 / 1302) | - | - |
| S1 lectures interdites refusées (4 cas) | 0 / 4 | 4 / 4 | 4 / 4 | atteint |
| S2 modifications interdites refusées (13 routes) | 0 / 13 | 13 / 13 | 13 / 13 | atteint |
| S1 vulnérabilités SonarQube api, hors thème `src/assets` | 4 | 0 | 0 | atteint |
| S1 note de sécurité SonarQube api (information, thème compris) | D | A | - | - |
| S1 vulnérabilités SonarQube web, hors thème `src/assets` | 3 | 0 | 0 | atteint |
| S1 vulnérabilités SonarQube web, thème `src/assets` (compté à part) | 3 | 3 | - | - |
| S1 note de sécurité SonarQube web (information, thème compris) | E | C | - | - |
| ISO 5055 api, Sécurité (occurrences) | 2 | 0 | ≤ 2 (0 nouvelle) | atteint |
| ISO 5055 api, Maintenabilité (occurrences) | 2 | 0 | ≤ 2 (0 nouvelle) | atteint |
| ISO 5055 api, Fiabilité (information) | 46 | 2 | - | - |
| ISO 5055 web, Sécurité (occurrences) | 17 | 15 | ≤ 17 (0 nouvelle) | atteint |
| ISO 5055 web, Maintenabilité (occurrences) | 0 | 0 | ≤ 0 (0 nouvelle) | atteint |
| ISO 5055 web, Fiabilité (information) | 0 | 0 | - | - |

Tests S1/S2 et témoin dans Failsafe : 31 (en échec : 0). Sources : docs/mesures/v0 (v0) et sorties de scripts/mesure-v1-ines.sh.
