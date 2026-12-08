# Mesures v0 : famille orientée objet (CK)

Auteure : Rihab Gharbi. Version mesurée : tag `v0-baseline` (commit `84216f3`), API Java dans `../v0/api/src/main/java`. Mesures du 07/12/2026.

## 1. Pourquoi CK

- Le contrat (ligne M1 « 0 classe avec plus de 7 niveaux d'héritage », ISO/IEC 5055, CWE-1074) désigne CK comme outil pour la profondeur d'héritage (DIT).
- CK calcule les métriques de Chidamber et Kemerer (CBO, DIT, NOC, WMC, RFC, LCOM) et le LOC, classe par classe, ce qui forme la famille « orientée objet » demandée.
- CK fait une analyse statique du code source Java : son README précise qu'il n'a pas besoin de code compilé. Il se lance donc sur `../v0` sans modifier ni compiler l'application.
- Il sort un fichier CSV par classe et par méthode : les chiffres v0 et v1 se comparent ligne à ligne, avec la même commande.

## 2. Outil et commande

| Élément | Valeur |
|---|---|
| CK | dépôt `github.com/mauricioaniche/ck`, commit **`8a1ef91`** (`git describe --tags` : `ck-0.7.0-21-g8a1ef91`), jar `ck-0.7.1-SNAPSHOT-jar-with-dependencies.jar` |
| Construction | `docker run --rm -v "<ck>:/ck" -w /ck maven:3.9-eclipse-temurin-17 mvn -B -DskipTests clean package` → BUILD SUCCESS |
| Exécution | Java 21.0.13 |

```bash
java -jar ~/outils/ck/target/ck-0.7.1-SNAPSHOT-jar-with-dependencies.jar \
  ../v0/api/src/main/java false 0 false docs/mesures/v0/oo/
```

Paramètres : `false` = ne pas utiliser les jars du projet pour résoudre les types ; `0` = taille de lot automatique ; `false` = pas de métriques par variable et par champ. Sortie : `Metrics extracted!!!` (les avertissements log4j signalent seulement l'absence de configuration de log).

Fichiers produits : `class.csv` (130 lignes) et `method.csv` (487 lignes). Captures : `captures/38-ck-build.png` (construction) et `captures/39-ck-execution.png` (exécution). Statistiques calculées avec Python (`csv`, `statistics`) sur `class.csv`.

## 3. Résultats

130 entrées : 101 classes, 20 interfaces, 8 enums, 1 classe anonyme.

| Métrique | Ce qu'elle mesure (README de CK) | Moyenne | Médiane | Max | Classe du max |
|---|---|---|---|---|---|
| CBO | nombre de classes dont la classe dépend (hors classes de Java) | 6,34 | 3 | **78** | DomiAffaireServiceImpl |
| DIT | profondeur d'héritage (au moins 1, car tout hérite de `Object`) | 1,32 | 1 | 3 | 19 exceptions métier |
| NOC | nombre de sous-classes directes | 0,02 | 0 | 3 | UserDTO |
| WMC | complexité de McCabe (instructions de branchement) | 6,50 | 0 | **206** | DomiAffaireServiceImpl |
| RFC | appels de méthodes uniques | 6,09 | 0 | **278** | DomiAffaireServiceImpl |
| LCOM | manque de cohésion des méthodes | 33,50 | 0 | 3 916 | DomiAffaireService (interface) |
| LOC | lignes de code sans lignes vides ni commentaires | 29,81 | 5 | **1 179** | DomiAffaireServiceImpl |

### Top 5

| Rang | LOC | CBO | WMC | RFC |
|---|---|---|---|---|
| 1 | DomiAffaireServiceImpl 1 179 | DomiAffaireServiceImpl 78 | DomiAffaireServiceImpl 206 | DomiAffaireServiceImpl 278 |
| 2 | AdminController 545 | AdminController 41 | AdminController 157 | AdminController 76 |
| 3 | AccountantController 243 | DomiAffaireService 33 | DomiAffaireService 89 | ReservationServiceImpl 68 |
| 4 | ClientController 239 | Mapper 32 | AccountantController 68 | DeadlineServiceImpl 52 |
| 5 | ReservationServiceImpl 163 | ClientController 26 | ClientController 57 | AccountantController 38 |

## 4. Ligne M1 du contrat : DIT > 7

| | |
|---|---|
| **Valeur v0** | **0 classe avec DIT > 7** (seuil : 0) → objectif atteint |
| **Outil** | CK, commit 8a1ef91 |
| **Commande** | commande de la section 2, puis comptage de la colonne `dit` de `class.csv` |
| **Répartition** | DIT 1 : 107 · DIT 2 : 4 (JwtAuthenticationFilter, AccountantDTO, ClientDTO, AdminDTO) · DIT 3 : 19 (les exceptions `…Exception extends Exception`) |

**Interprétation.** L'héritage n'est pas un problème dans v0 : la profondeur maximale est 3, et elle vient des exceptions métier qui héritent de `Exception`. Seul `UserDTO` a des sous-classes (3). Le problème de modularité ne vient pas de l'héritage, mais de la taille et du couplage d'une seule classe.

## 5. Interprétation

- **Une classe concentre la complexité.** `DomiAffaireServiceImpl` est première pour LOC, CBO, WMC et RFC. Les valeurs typiques sont faibles (médiane de CBO = 3, de LOC = 5), donc la plupart des classes sont petites ; le problème est concentré dans ce service et, ensuite, dans `AdminController`.
- **Interface très peu cohésive.** `DomiAffaireService` a le LCOM le plus élevé (3 916) : elle déclare les méthodes de domaines très différents. Le README de CK indique que ce premier LCOM n'est pas fiable ; la valeur est publiée comme indice, pas comme mesure du contrat.
- **Lien avec M1.** CK confirme SonarQube : même classe en tête pour la taille (LOC 1 179 pour CK, 1 396 lignes de code pour SonarQube : les deux outils ne comptent pas les lignes de la même façon) et pour le couplage.

## 6. Écart entre CK et SonarQube sur le couplage

CK trouve **8 classes avec CBO > 20** : AuthController 25, Mapper 32, DomiAffaireService 33, DomiAffaireServiceImpl 78, ReservationServiceImpl 21, DomiciliationRequest 21, ClientController 26, AdminController 41. SonarQube (règle S1200) en trouve **4**. Les deux outils ne comptent pas les dépendances de la même manière. La valeur du contrat pour M1 est celle de SonarQube (S1200) ; le CBO de CK est publié comme famille orientée objet, avec la même méthode en v1.

## 7. Limites

- Seule l'API Java est mesurée : CK ne lit pas le TypeScript.
- La colonne `file` de `class.csv` contient le chemin local de la machine de mesure (`C:\Users\…\v0\…`).
- CK a été construit depuis la branche `master` (commit 8a1ef91, après le tag `ck-0.7.0`). La v1 doit utiliser le même jar.
