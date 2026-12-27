# Phase Control : partie de Rihab Gharbi (actions 1, 6, 7, 13, 18, 20, 22, 27)

La phase Control vérifie que l'amélioration tient : des verrous empêchent le retour en arrière, puis les mesures v0 sont
refaites avec les mêmes outils. Cette partie couvre M1 (Modularité), M2 (Réutilisabilité) et la famille orientée objet (CK).

**Commit mesuré : le tag `v1-final` (`a9c3044`), le 27/12/2026.** La mesure a été lancée sur le poste de Wassim avec
`scripts/mesure-v1-rihab.sh`. Les valeurs S1200, S104 et DIT sont aussi celles du pipeline `ci` n° 179, lancé sur `main`
pour le même commit.

## 1. Ce qui empêche le retour en arrière

| Verrou | Où | Ce qu'il bloque | Mesure protégée |
|---|---|---|---|
| Règles `java:S1200`, `java:S104` et `typescript:S104`, 0 occurrence autorisée | `qualite/quality-gate.json`, `scripts/sonar_ci.py regles` (action 18) | une classe trop couplée, un fichier trop long | M1 |
| Profondeur d'héritage, 7 niveaux au maximum | `scripts/heritage.py` (action 27) | une hiérarchie de classes trop profonde | M1 |
| Duplication du nouveau code ≤ 3 % | Quality Gate DomiAffaire (action 18) | du code copié dans une PR | M2 |
| Couverture du nouveau code de l'API ≥ 80 % | Quality Gate DomiAffaire (action 18) | du code ajouté sans test | M5 |
| `RoutesControleursTest` et `ApplicationExceptionHandlerTest` | tests unitaires de l'API (actions 18, 20) | une route qui répond 5xx, une erreur mal traduite en code HTTP | contrôleurs |
| PR relue par un autre membre et 10 contrôles verts | règles de `develop` et `main` (action 13) | un changement non relu ou un pipeline rouge | toutes |

**La preuve que cela bloque :** la PR de démonstration #47 a été refusée par le pipeline, avec 8,55 % de duplication et
51,6 % de couverture sur le nouveau code. Elle a été fermée sans fusion.

## 2. Re-mesure v1

**Mêmes outils et mêmes réglages que v0** : SonarQube 26.10.0.133078, profil DomiAffaire restauré depuis
`docs/mesures/v0/sonarqube`, CK au commit `8a1ef91`, code pris par `git archive`. Les exports sont faits par
`scripts/analyse-rihab.sh`, le script de v0, sans changement.

**Contrôle de la méthode.** v0 a été analysée de nouveau juste avant v1, sur le même serveur. Les duplications trouvées sont
exactement celles publiées à v0 (588 lignes dans l'API, 5 838 dans le client). L'écart entre v0 et v1 vient donc du code.

**Comment la rejouer.** Les 2 commandes sont en tête de `scripts/mesure-v1-rihab.sh`. Fichiers bruts :
`docs/mesures/v1/sonarqube/` et `docs/mesures/v1/oo/`.

| Mesure | v0 | v1 (`v1-final`) | Seuil du contrat | Atteint ? |
|---|---|---|---|---|
| M1 classes couplées à plus de 20 classes (S1200) | 4 | 0 | 0 | oui |
| M1 fichiers Java de plus de 750 lignes (S104) | 1 | 0 | 0 | oui |
| M1 fichiers TypeScript de plus de 1 000 lignes (information) | 0 | 0 | - | - |
| M1 classes avec plus de 7 niveaux d'héritage (CK) | 0 (max 3) | 0 (max 4) | 0 | oui (déjà atteint à v0) |
| M2 duplication du nouveau code, API | - | 1,2 % | ≤ 3 % | oui, voir 2.2 |
| M2 duplication du nouveau code, client | - | 0,9 % | ≤ 3 % | oui |
| M2 duplication de tout le code, API (information) | 8,8 % (588 lignes) | 2,8 % (175 lignes) | - | - |
| M2 duplication de tout le code, client (information) | 10,0 % (5 838 lignes) | 9,1 % (5 321 lignes) | - | - |

### 2.1 Modularité : la grosse classe a disparu

À v0, `DomiAffaireServiceImpl` faisait presque tout. Elle n'existe plus : l'action 7 l'a remplacée par des services d'un
seul domaine. Le DIT maximal passe de 3 à 4 à cause de `ExceptionMetier`, le parent commun des exceptions. C'est un choix
voulu, et on reste loin de la limite de 7.

### 2.2 Duplication : bonne dans l'API, encore haute dans le client

- **API.** Les copies venaient surtout du même `try/catch` répété dans les contrôleurs. Le gestionnaire d'erreurs commun
  (action 20) l'a supprimé : 133 `catch` à v0, 0 à v1.
- **Comment lire le 1,2 %.** SonarQube compte aussi les lignes de tests dans le nouveau code (6 303 lignes). Si on prend
  seulement le code de l'application (74 lignes copiées sur 3 024 ajoutées, d'après Git), on trouve 2,4 %. Le seuil de 3 %
  est respecté dans les deux cas.
- **Client.** Le total a peu baissé. Aucune action ne visait l'ancien code du client : l'action 6 bloque seulement les
  nouvelles copies. Les plus grosses sont dans les bibliothèques du thème (`chart.js`, `maps.js`) et dans le formulaire de
  domiciliation (822 lignes).

### 2.3 Famille orientée objet (CK)

Il n'y a pas de seuil dans le contrat pour ces métriques : elles servent à comparer.

| Métrique | v0, moyenne / max | v1, moyenne / max | Classe du max à v1 |
|---|---|---|---|
| CBO, couplage | 6,34 / 78 | 7,08 / 31 | `ApplicationExceptionHandler` |
| WMC, complexité | 6,50 / 206 | 3,51 / 30 | `DomiciliationService`, `DeadlineServiceImpl` |
| RFC, méthodes appelées | 6,09 / 278 | 5,89 / 68 | `DomiciliationService` |
| LCOM, manque de cohésion | 33,50 / 3 916 | 4,33 / 78 | `Mapper`, `DomiciliationService` |
| LOC, lignes de code | 29,81 / 1 179 | 17,65 / 131 | `DomiciliationService` |
| Nombre d'entrées (classes, interfaces, énumérations) | 130 | 164 | - |

- **Les maximums ont beaucoup baissé.** Le code est réparti dans plus de classes, plus petites et plus simples.
- **Le couplage moyen a un peu augmenté** (6,34 → 7,08). C'est le prix du découpage : des classes séparées doivent
  s'appeler entre elles.
- **CK et SonarQube ne comptent pas pareil.** CK trouve encore 7 classes avec un CBO supérieur à 20 (8 à v0), alors que
  SonarQube n'en trouve aucune. La valeur du contrat est celle de SonarQube, comme à v0. La première,
  `ApplicationExceptionHandler`, est couplée à beaucoup d'exceptions parce que son rôle est de toutes les traiter.

## 3. Autres actions

| Action | v0 | v1 (`v1-final`) | Source |
|---|---|---|---|
| 1 Réponses `ResponseEntity<?>` dans les contrôleurs | 130 | 0 | `git grep` sur les 2 tags |
| 20 Blocs `catch` dans les contrôleurs | 133 | 0 | `git grep` sur les 2 tags |
| 13 PR fusionnées dans `develop` | 0 | 72 | GitHub, 27/12/2026 |
| 13 Commits arrivés sur `main` sans PR, après v0 | - | 0 (3 livraisons, 3 PR) | `git log --first-parent` |
| 22 Print, Filters et Search dans les consultations | sans effet | fonctionnent sur les 4 pages | essai dans l'application (captures `docs/improve/captures/rihab/22-*`) |

## 4. Ce qu'il reste à surveiller

- **La duplication de l'API est à 2,8 %** pour tout le code, juste sous 3 %. Les copies restantes sont entre des
  contrôleurs voisins (`AccountantController`, `ClientController`) et entre `DomiciliationRequest` et son DTO.
- **L'ancien code du client** devrait être nettoyé en commençant par le formulaire de domiciliation. C'est aussi la page que
  les testeurs ont trouvée la plus difficile (action 25).

## 5. Lignes pour `docs/tableau-de-bord.md`

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Maintenabilité (Modularité) | M1 classes couplées à plus de 20 classes (S1200) | 4 | 0 | 0 | Oui : service découpé par domaine (action 7), règle bloquante (action 18) |
| Maintenabilité (Modularité) | M1 fichiers Java de plus de 750 lignes (S104) | 1 | 0 | 0 | Oui : `DomiAffaireServiceImpl` n'existe plus (action 7) |
| Maintenabilité (Modularité) | M1 classes avec plus de 7 niveaux d'héritage | 0 (max 3) | 0 (max 4) | 0 | Oui, déjà atteint à v0 ; contrôle bloquant (action 27) |
| Maintenabilité (Réutilisabilité) | M2 duplication du nouveau code (API ; client) | - | 1,2 % ; 0,9 % | ≤ 3 % | Oui (actions 6, 18) ; 2,4 % pour l'API sans compter les tests (2.2) |
| Maintenabilité (Réutilisabilité) | M2 duplication de tout le code (API ; client) | 8,8 % ; 10,0 % | 2,8 % ; 9,1 % | pas de seuil | Forte baisse dans l'API (action 20) ; peu de changement dans le client, non visé par une action (2.2) |
| Famille orientée objet | CBO, moyenne / max | 6,34 / 78 | 7,08 / 31 | pas de seuil | Maximum en baisse ; moyenne un peu plus haute à cause du découpage (2.3) |
| Famille orientée objet | WMC, moyenne / max | 6,50 / 206 | 3,51 / 30 | pas de seuil | En baisse (action 7) (2.3) |
