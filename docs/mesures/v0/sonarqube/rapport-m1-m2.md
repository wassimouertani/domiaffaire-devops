# Mesures v0 : M1 Modularité et M2 Réutilisabilité (SonarQube)

Auteure : Rihab Gharbi. Version mesurée : tag `v0-baseline` (commit `84216f3`), dossier `../v0`. Mesures du 07/12/2026.
Contrat : `docs/contrat-qualite.md`, lignes M1 et M2.

## 1. Environnement

| Élément | Valeur |
|---|---|
| SonarQube | Community Build **26.10.0.133078** (mode MQR), image Docker `sonarqube:community` |
| Base de données | PostgreSQL **17** (image `postgres:17`) |
| Analyse de l'API | `sonar-maven-plugin` **5.9.0.7382**, Java 21.0.13, Maven Wrapper du projet |
| Analyse du client | SonarScanner CLI **8.5.0.16571**, image `sonarsource/sonar-scanner-cli@sha256:8bb84373f00346f9a579adb7ccb2999f8cd050ab7167fa9ae08a16069de03c84` |
| Projets SonarQube | `domiaffaire-api-v0` (API Spring Boot) et `domiaffaire-web-v0` (client Angular) |

### Profil de règles `DomiAffaire` (créé et exporté avant l'analyse)

SonarQube 26.10 n'a plus de profil nommé « Sonar way ». Il propose Sonar way core, extended, comprehensive et agentic AI. La documentation SonarSource indique que « Sonar way comprehensive » remplace l'ancien « Sonar way ». Décision de l'équipe : copier **Sonar way comprehensive**.

| Langage | Base | Règles ajoutées | Seuils | Règles actives | Export |
|---|---|---|---|---|---|
| Java | Sonar way comprehensive (618) | S1200, S104, S1541 | S1200 = 20, S104 = 750, S1541 = 20, S3776 = 15 (déjà active) | **621** | `profil-java-DomiAffaire.xml` |
| TypeScript | Sonar way comprehensive (439) | S104, S1541, S106 | S104 = 1000 (valeur par défaut, non modifiée), S1541 = 20, S3776 = 15 (déjà active) | **442** | `profil-ts-DomiAffaire.xml` |

- La règle S1148 de l'étape 5.5 n'existe pas dans SonarQube 26.10. `printStackTrace()` y est signalé par la règle java:S4507 (déjà active dans le profil). Ce point concerne M3.
- La règle S1200 n'existe pas pour TypeScript. Le seuil de 750 lignes du contrat porte sur le Java ; pour TypeScript, S104 garde sa valeur par défaut de 1000 (vérifiée avec `api/rules/search?rule_key=typescript:S104&f=params` : `"defaultValue":"1000"`).
- En TypeScript, S106 a été activée en plus de la liste de l'étape 5.5 (le profil TS d'Ines, `iso5055/profil-sonarqube/DomiAffaire-ts.xml`, en a 441). Cette règle ne change aucune valeur de M1 ni de M2 ; seul le total d'issues du client (section 4) l'inclut.
- Les deux profils sont des copies sans parent : leurs règles ne changeront pas avec une mise à jour de SonarQube, donc la v1 sera mesurée avec les mêmes règles.
- Captures : `captures/06-sonarqube-version-page.png` (version), `captures/12-profil-java-verification.png` et `captures/18-profil-ts-verification.png` (règles et seuils vérifiés par l'API).
- Les deux profils sont **Default**. Vérifié dans les journaux d'analyse : `Quality profile for java: DomiAffaire` et `Quality profile for ts: DomiAffaire`.

### Commandes d'analyse

```bash
# API, dans ../v0/api
./mvnw -B -DskipTests compile org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
  -Dsonar.host.url=http://localhost:9000 -Dsonar.token=$SONAR_TOKEN -Dsonar.projectKey=domiaffaire-api-v0

# Client, dans ../v0/web-client-07-06-2024
MSYS_NO_PATHCONV=1 docker run --rm -v "$PWD:/usr/src" sonarsource/sonar-scanner-cli \
  -Dsonar.host.url=http://host.docker.internal:9000 -Dsonar.token=$SONAR_TOKEN \
  -Dsonar.projectKey=domiaffaire-web-v0 -Dsonar.sources=src
```

Résultat : `ANALYSIS SUCCESSFUL` pour les deux projets (captures `captures/22-analyse-api-v0.png` et `captures/27-analyse-web-v0.png`). Le jeton d'analyse (`$SONAR_TOKEN`) et le jeton de lecture (`$SONAR_READ`, pour l'API Web) ne sont écrits dans aucun fichier.

## 2. M1 Modularité

### 2.1 Classes couplées à plus de 20 classes (règle S1200)

| | |
|---|---|
| **Valeur v0** | **4 classes** (seuil du contrat : 0) |
| **Outil** | SonarQube 26.10.0.133078, règle java:S1200 (max = 20) |
| **Commande** | `curl -s -u "$SONAR_TOKEN:" "http://localhost:9000/api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S1200&resolved=false&ps=500" -o m1-S1200-api-v0.json` |
| **Fichier** | `m1-S1200-api-v0.json` ; capture `captures/32-m1-S1200-S104.png` |

| Classe | Nombre de classes dont elle dépend |
|---|---|
| `services/DomiAffaireServiceImpl.java` | **65** |
| `mappers/Mapper.java` | 31 |
| `controllers/AdminController.java` | 30 |
| `services/ReservationServiceImpl.java` | 26 |

**Interprétation.** L'objectif n'est pas atteint : 4 classes dépassent 20 dépendances. `DomiAffaireServiceImpl` en a 65, plus de trois fois la limite. Une seule classe concentre donc une grande partie des dépendances de l'application : une modification d'une de ces 65 classes peut obliger à modifier ce service. S1200 ne concerne que l'API : la règle n'existe pas pour TypeScript.

### 2.2 Fichiers de plus de 750 lignes (règle S104)

| | |
|---|---|
| **Valeur v0** | **1 fichier Java** (seuil du contrat : 0) ; 0 fichier TypeScript de plus de 1000 lignes |
| **Outil** | SonarQube 26.10.0.133078, règles java:S104 (Max = 750) et typescript:S104 (maximum = 1000, par défaut) |
| **Commandes** | `curl -s -u "$SONAR_TOKEN:" "http://localhost:9000/api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S104&resolved=false&ps=500" -o m1-S104-api-v0.json` <br> même commande avec `componentKeys=domiaffaire-web-v0&rules=typescript:S104` → `m1-S104-web-v0.json` |
| **Fichiers** | `m1-S104-api-v0.json`, `m1-S104-web-v0.json` ; capture `captures/32-m1-S1200-S104.png` |

Le fichier en cause est `services/DomiAffaireServiceImpl.java` : « This file has 1 396 lines, which is greater than 750 authorized ».

**Mesures de ce fichier** (`api/measures/component_tree?component=domiaffaire-api-v0&qualifiers=FIL&q=DomiAffaireServiceImpl&metricKeys=lines,ncloc,complexity` → `m1-DomiAffaireServiceImpl-api-v0.json`, capture `captures/34-DomiAffaireServiceImpl-mesures.png`) :

| Mesure | Valeur | Ce qu'elle compte |
|---|---|---|
| `ncloc` (SonarQube) | **1 396** | lignes de code, sans lignes vides ni commentaires : c'est ce que compte S104 |
| `lines` (SonarQube) | 1 586 | toutes les lignes du fichier |
| `wc -l` sur le fichier de v0 | 1 585 | retours à la ligne (la dernière ligne n'en a pas) |
| `complexity` (SonarQube) | 244 | complexité cyclomatique totale du fichier |
| Repositories injectés (`grep -c "private final .*Repository"`) | **14** | User, File, Room, Chat, Message, ConsultationRequest, DomiciliationRequest, Pack, ResponseDomiAdmin, ResponseClient, Blog, BlogCategory, Faq, Deadline |

**Interprétation.** L'objectif n'est pas atteint : `DomiAffaireServiceImpl` contient 1 396 lignes de code, presque le double de la limite de 750. Ses 14 repositories montrent qu'il traite des sujets très différents (utilisateurs, fichiers, salles, chat, messages, consultations, domiciliations, packs, réponses, blogs, FAQ, échéances). C'est la même classe qu'en 2.1 : un seul fichier explique à la fois le pire couplage et le seul dépassement de taille. Côté client, aucun fichier TypeScript ne dépasse 1000 lignes.

### 2.3 Profondeur d'héritage (DIT > 7)

Cette ligne de M1 est mesurée avec CK : voir `docs/mesures/v0/oo/rapport-ck.md`. Valeur v0 : **0 classe avec DIT > 7** (DIT maximal = 3).

### 2.4 Bilan M1

| Mesure | Seuil v1 | Valeur v0 | Atteint en v0 ? |
|---|---|---|---|
| Classes couplées à plus de 20 classes (S1200) | 0 | 4 | Non |
| Fichiers de plus de 750 lignes (S104) | 0 | 1 | Non |
| Classes avec DIT > 7 (CK) | 0 | 0 | Oui |

## 3. M2 Réutilisabilité : duplications

| | |
|---|---|
| **Valeur v0** | API **8,8 %** de lignes dupliquées ; client **10,0 %** (code global) |
| **Outil** | SonarQube 26.10.0.133078 (détection des duplications du moteur, pas une règle du profil) |
| **Commandes** | `curl -s -u "$SONAR_READ:" "http://localhost:9000/api/measures/component?component=domiaffaire-<api\|web>-v0&metricKeys=duplicated_lines_density,duplicated_lines,duplicated_blocks,duplicated_files,lines"` <br> `curl -s -u "$SONAR_READ:" "http://localhost:9000/api/measures/component_tree?component=domiaffaire-<api\|web>-v0&qualifiers=FIL&metricKeys=duplicated_lines,duplicated_lines_density,duplicated_blocks&s=metric&metricSort=duplicated_lines&asc=false&metricSortFilter=withMeasuresOnly&ps=500"` <br> `curl -s -u "$SONAR_READ:" "http://localhost:9000/api/duplications/show?key=domiaffaire-api-v0:src/main/java/com/domiaffaire/api/controllers/<Controleur>.java"` |
| **Fichiers** | captures `captures/35-m2-duplications-global.png` et `captures/37-m2-blocs-controleurs.png` ; `m2-duplications-{api,web}-v0.json`, `m2-duplications-fichiers-{api,web}-v0.json`, `m2-blocs-{Accountant,Client,Admin,User}Controller-api-v0.json` |

### 3.1 Valeurs globales

| Projet | % lignes dupliquées | Lignes dupliquées | Blocs | Fichiers touchés | Lignes totales |
|---|---|---|---|---|---|
| API | **8,8 %** | 588 | 28 | 9 | 6 701 |
| Client | **10,0 %** | 5 838 | 334 | 53 | 58 562 |

Le seuil du contrat (≤ 3 %) porte sur le **nouveau code**, comme la condition du Quality Gate de SonarQube. En v0, il n'y a pas encore de nouveau code : la valeur v0 publiée ici est le pourcentage sur **tout** le code, et c'est le point de départ. Le seuil de 3 % se vérifie en v1, sur le code réécrit.

### 3.2 API : fichiers les plus dupliqués

| Fichier | Lignes dupliquées | % du fichier | Blocs |
|---|---|---|---|
| controllers/AccountantController.java | 157 | 51,8 % | 5 |
| controllers/ClientController.java | 136 | 43,3 % | 7 |
| controllers/AdminController.java | 97 | 14,4 % | 3 |
| controllers/UserController.java | 79 | 55,6 % | 4 |
| services/DomiAffaireServiceImpl.java | 41 | 2,6 % | 5 |
| entities/DomiciliationRequest.java | 29 | 30,5 % | 1 |
| dto/DomiciliationRequestDTO.java | 29 | 44,6 % | 1 |
| entities/ReservationRequest.java | 10 | 26,3 % | 1 |
| dto/ReservationRequestDTO.java | 10 | 38,5 % | 1 |

Les 4 contrôleurs représentent **469 des 588 lignes dupliquées** de l'API (≈ 80 %).

### 3.3 API : principaux blocs copiés

| # | Bloc copié (fichier : lignes) |
|---|---|
| 1 | AccountantController 228-263 = ClientController 239-273 = UserController 57-91 (3 copies : `saveBlog`, `unsaveBlog`, `saved-blogs`) |
| 2 | AccountantController 135-186 = AdminController 382-433 (ajout d'un blog : contrôle du type d'image puis `try/catch`) |
| 3 | ClientController 239-287 = UserController 57-105 |
| 4 | AccountantController 268-297 = AdminController 433-462 |
| 5 | AccountantController 32-55 = ClientController 39-62 |
| 6 | ClientController 177-195 = UserController 33-49 |
| 7 | AccountantController 205-219 = ClientController 225-239 |
| 8 | ClientController 138-153 = AdminController 189-204 |
| 9 | ClientController 296-309 = UserController 124-136 |

Contenu vérifié dans v0 en lecture seule (`git show v0-baseline:api/src/main/java/com/domiaffaire/api/controllers/AccountantController.java | sed -n '228,263p'`). Chaque méthode répète le même schéma :

```java
try {
    return ResponseEntity.status(HttpStatus.OK).body(service.saveBlogForClient(id));
} catch (BlogNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body("{\"message\":\"" + e.getMessage() + "\"}");
} catch (UserNotFoundException e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body("{\"message\":\"" + e.getMessage() + "\"}");
}
```

Nombre de `try {` / `catch (` dans v0 (`grep -c`) : AdminController 44 / 56, AccountantController 20 / 30, ClientController 24 / 28, UserController 10 / 14.

Une classe `@RestControllerAdvice` existe déjà (`advice/ApplicationExceptionHandler.java`), mais elle n'a qu'un seul `@ExceptionHandler`, pour `MethodArgumentNotValidException`. Les exceptions métier sont attrapées une par une dans chaque contrôleur.

**Interprétation.** L'API a 8,8 % de lignes dupliquées, presque trois fois le seuil visé pour le nouveau code. La cause principale est identifiée : la même gestion d'erreur (appeler le service, attraper l'exception, renvoyer `{"message": …}` avec un code 404) est copiée dans les contrôleurs, au lieu d'être écrite une seule fois dans `ApplicationExceptionHandler`. Corriger une erreur dans ce code demande donc de la corriger dans plusieurs fichiers.

### 3.4 Client : répartition

Lignes dupliquées par type de fichier (calcul sur `m2-duplications-fichiers-web-v0.json`) : HTML **2 736** (20 fichiers), TypeScript **1 546** (28 fichiers), `src/assets/js` **1 556** (5 fichiers).

Fichiers les plus dupliqués : `src/assets/js/chart.js` 909, `domiciliation-request.component.html` 822, `src/assets/js/maps.js` 518, `accepted-requests.component.html` 242, `validated-consultations.component.html` 218.

**Interprétation.** Le client a 10,0 % de lignes dupliquées. Les gabarits HTML sont la première source (2 736 lignes), surtout dans les pages de l'espace comptable et du profil, qui répètent la même structure de page.

**Limite.** `src/assets/js/` contient des bibliothèques JavaScript copiées dans le projet (`chart.js`, `maps.js`…). Elles sont analysées parce que la commande de l'étape 5.5 utilise `sonar.sources=src`. Elles comptent pour 1 556 des 5 838 lignes dupliquées. La mesure n'a pas été modifiée ; la même commande sera utilisée en v1.

## 4. Contexte (page Overview de SonarQube, code global)

| Indicateur | API v0 | Client v0 |
|---|---|---|
| Lignes de code | 5,6k | 37k |
| Issues ouvertes | 469 | 538 |
| Issues Sécurité / Fiabilité / Maintenabilité | 4 / 64 / 422 | 6 / 247 / 335 |
| Couverture de tests | 0,0 % | 0,0 % |
| Quality Gate | Passed | Passed |

« Passed » n'a pas de valeur ici : la porte par défaut ne regarde que le nouveau code, et v0 n'en a pas. Une même issue peut toucher plusieurs qualités, d'où un total supérieur au nombre d'issues.

## 5. Fichiers de ce dossier

| Fichier | Contenu |
|---|---|
| `profil-java-DomiAffaire.xml`, `profil-ts-DomiAffaire.xml` | Export des profils (621 et 442 règles) |
| `m1-S1200-api-v0.json`, `m1-S104-api-v0.json`, `m1-S104-web-v0.json` | Issues S1200 et S104 |
| `m1-DomiAffaireServiceImpl-api-v0.json` | lines, ncloc, complexity du fichier |
| `m2-duplications-*.json`, `m2-blocs-*.json` | Duplications globales, par fichier, et blocs des contrôleurs |
