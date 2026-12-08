# S3 Authenticité — mesures v0

Responsable : Wassim Ouertani. Version mesurée : tag `v0-baseline` (commit `84216f3`), sans aucune modification du code.

Rappel du contrat (`docs/contrat-qualite.md`, S3) :
- secrets écrits en dur (code + historique) : seuil v1 = **0** ;
- inscription comptable sans code valide refusée : seuil v1 = **100 %** ;
- jeton JWT mal signé ou expiré refusé : seuil v1 = **100 %**.

---

## 1. Environnement de mesure

| Élément | Valeur |
|---|---|
| SonarQube | Community Build **26.10.0.133078**, mode **MQR**, image Docker `sonarqube:community`, base PostgreSQL 17 |
| Analyse API | `sonar-maven-plugin` **5.8.0.7211**, Java 21 (code compilé en `release 17`) |
| Analyse client | SonarScanner CLI **8.5.0.16571** (Docker `sonarsource/sonar-scanner-cli`) |
| Profil Java | `DomiAffaire` = *Sonar way comprehensive* (618 règles) + S1200 (max 20) + S104 (max 750) + S1541 (seuil 20) = **621 règles** |
| Profil TypeScript | `DomiAffaire` = *Sonar way comprehensive* (439 règles) + S104 (max 1000, valeur par défaut TS) + S1541 (seuil 20) = **441 règles** |
| Preuve des profils | `sonarqube-profil/profil-java-v0.xml`, `sonarqube-profil/profil-typescript-v0.xml` (exports « Back up ») |

Le profil « Sonar way » cité dans le contrat s'appelle **Sonar way comprehensive** dans SonarQube 26.10 (documentation
SonarSource : il remplace l'ancien « Sonar way »). La règle S1148 n'existe pas dans cette version
(`api/rules/show?key=java:S1148` → « Rule not found »).

## 2. Commandes exécutées

```cmd
:: API (dans v0\api)
mvnw.cmd -B -DskipTests compile org.sonarsource.scanner.maven:sonar-maven-plugin:sonar ^
  -Dsonar.host.url=http://localhost:9000 -Dsonar.token=%SONAR_TOKEN% -Dsonar.projectKey=domiaffaire-api-v0

:: Client (dans v0\web-client-07-06-2024)
docker run --rm -v "%cd%:/usr/src" sonarsource/sonar-scanner-cli -Dsonar.host.url=http://host.docker.internal:9000 ^
  -Dsonar.token=%SONAR_TOKEN% -Dsonar.projectKey=domiaffaire-web-v0 -Dsonar.sources=src

:: Extraction des résultats (dans domiaffaire-devops)
curl -s -u %SONAR_TOKEN%: "http://localhost:9000/api/issues/search?componentKeys=domiaffaire-api-v0&cwe=798&ps=500" -o docs\mesures\v0\securite\sonarqube\api-cwe798.json
curl -s -u %SONAR_TOKEN%: "http://localhost:9000/api/issues/search?componentKeys=domiaffaire-web-v0&cwe=798&ps=500" -o docs\mesures\v0\securite\sonarqube\web-cwe798.json
curl -s -u %SONAR_READ%: "http://localhost:9000/api/hotspots/search?project=domiaffaire-api-v0&ps=500" -o docs\mesures\v0\securite\sonarqube\api-hotspots.json
curl -s -u %SONAR_READ%: "http://localhost:9000/api/hotspots/search?project=domiaffaire-web-v0&ps=500" -o docs\mesures\v0\securite\sonarqube\web-hotspots.json
```
Les jetons (`SONAR_TOKEN` : jeton d'analyse, `SONAR_READ` : jeton utilisateur en lecture) sont des variables
d'environnement locales, jamais écrites dans le dépôt. Les exports complets des issues sont aussi conservés
(`sonarqube/api-issues-toutes.json` : 472 issues, `sonarqube/web-issues-toutes.json` : 386 issues).

## 3. Résultats SonarQube

| Mesure | API | Client | Fichier |
|---|---|---|---|
| Issues CWE-798 (identifiants écrits en dur) | **0** | **0** | `sonarqube/api-cwe798.json`, `sonarqube/web-cwe798.json` |
| Security hotspots (`api/hotspots/search`) | **0** | **0** | `sonarqube/api-hotspots.json`, `sonarqube/web-hotspots.json` |
| Issues avec impact Sécurité (export complet) | 4 : S4507 ×2, S5122 ×1, S4502 ×1 | 6 : S2245 ×4, S6268 ×2 | `sonarqube/*-issues-toutes.json` |

Détail des issues API à impact Sécurité : S4507 (fonction de débogage : `printStackTrace`) dans
`ReservationServiceImpl.java` lignes 130 et 154 ; S5122 (CORS) dans `SimpleCorsFilter.java` ligne 29 ; S4502 (CSRF).

## 4. Interprétation

- SonarQube 26.10 ne signale **aucun** identifiant écrit en dur (CWE-798) dans l'API ni dans le client.
  Pourtant, le code d'inscription comptable `"abcd"` est écrit en dur dans `AuthServiceImpl.java` (ligne 46) :
  **SonarQube seul ne suffit pas pour mesurer S3**. C'est pourquoi la mesure des secrets se fait aussi avec
  Gitleaks et une règle dédiée (section 5).
- En mode MQR, les règles « sensibles » (S4507, S5122, S2245…) apparaissent comme issues, et l'API des hotspots
  renvoie 0 : à prendre en compte pour l'indicateur « hotspots revus » (S1).

**Limites :**
- L'analyse de l'API signale des imports ou types non résolus (« Unresolved imports/types ») : quelques problèmes
  peuvent ne pas être détectés.
- **Version du plugin Maven :** cette analyse a utilisé `sonar-maven-plugin` 5.8.0.7211 (version non fixée dans la
  commande), alors que l'analyse de référence de l'équipe (Rihab, `sonarqube/`) a utilisé **5.9.0.7382**. Les valeurs
  S3 tirées de SonarQube (0 CWE-798, 0 hotspot) sont les mêmes dans les deux analyses. Pour v1, toute l'équipe utilise
  la version de la référence, écrite dans la commande : `org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar`.

---

## 5. Gitleaks (secrets, code + historique)

**Outil :** Gitleaks **v8.30.1** (image Docker `zricethezav/gitleaks`, digest `sha256:c00b6bd0aeb3071cbcb79009cb16a60dd9e0a7c60e2be9ab65d25e6bc8abbb7f` ;
en v1, utiliser le tag fixe `zricethezav/gitleaks:v8.30.1`).

**Configuration :** `.gitleaks.toml` à la racine du dépôt =
- toutes les règles par défaut de Gitleaks (`useDefault = true`) ;
- une règle **`code-acces-en-dur`** pour **tout le code Java** : une valeur écrite en dur comparée à un code, un mot de
  passe, un jeton ou une clé reçus (`"…".equals(x.getCode())`, `x.getPassword().equals("…")`, etc.). Elle ne vise ni
  un fichier ni une valeur précise : à v1, elle trouvera aussi tout nouveau cas, pas seulement celui de v0 ;
- une liste d'exclusions pour des faux positifs vérifiés à la main : les sorties brutes des outils dans
  `docs/mesures/` (identifiants d'issues SonarQube pris pour des clés) et les commandes `curl -u "$SONAR_…:"`, qui
  lisent le jeton dans une variable.

Contrôle de la configuration (08/12/2026) : sur l'historique jusqu'à `v0-baseline`, sur **tout** l'historique du dépôt
et sur les fichiers actuels (`--no-git`), Gitleaks trouve le même et unique résultat (`AuthServiceImpl.java:46`).
Sans la liste d'exclusions, l'historique complet donnait 964 alertes, toutes des faux positifs de ce type.

**Commande (dans `domiaffaire-devops`) :**
```cmd
docker run --rm -v "%cd%:/repo" zricethezav/gitleaks:v8.30.1 detect --source /repo --log-opts="v0-baseline" ^
  --config /repo/.gitleaks.toml --report-format json --report-path /repo/docs/mesures/v0/securite/gitleaks-v0.json --redact -v
```
`--log-opts="v0-baseline"` limite l'analyse à l'historique jusqu'au tag v0 ; `--redact` masque la valeur trouvée
dans le rapport.

**Résultat :** `gitleaks-v0.json`

| Mesure | Valeur v0 | Détail |
|---|---|---|
| Commits analysés | 1 | historique jusqu'à `v0-baseline` (~20 Mo) |
| Secrets trouvés par les règles par défaut | **0** | |
| Secrets trouvés par la règle `code-acces-en-dur` | **1** | `api/src/main/java/com/domiaffaire/api/services/AuthServiceImpl.java`, ligne 46, commit `84216f3` |
| **Total secrets écrits en dur (S3)** | **1** | seuil v1 = 0 |

**Interprétation :**
- À v0, **1 secret** est écrit en dur dans le code : le code d'inscription des comptables. Toute personne qui lit le
  code (le dépôt est public) peut créer un compte comptable. Le seuil du contrat (0) n'est **pas atteint**.
- Les règles par défaut de Gitleaks et SonarQube (CWE-798) ne le détectent pas : la valeur est courte et sans forme
  de clé. Sans règle dédiée, ce défaut passerait inaperçu. La règle dédiée (générale, pas limitée à ce cas) sera
  gardée pour v1 et pour la CI.
- Correction prévue en Improve (pas avant la fin des mesures v0).

## 6. Tests d'authenticité (requêtes HTTP sur l'API v0 lancée)

**Méthode :** script `../securite-tests/s3/s3_tests_v0.py` (Python **3.12.3**, bibliothèque standard uniquement),
exécuté contre l'API v0 lancée en local (`mvnw.cmd spring-boot:run` dans le worktree `v0`, MongoDB `mongo:6.0`).
Le script **constate** la réponse HTTP de v0 ; il ne modifie pas le code. Les jetons de test sont fabriqués avec la
clé de l'API (`JWT_SECRET`, lue dans l'environnement, jamais affichée) ou avec une clé aléatoire.
Route protégée utilisée : `GET /api/users/blogs` (rôles CLIENT et ACCOUNTANT).

**Commande :** `python s3_tests_v0.py` (dans `docs/mesures/v0/securite-tests/s3/`).
**Résultats bruts :** `../securite-tests/s3/resultats-s3-v0.csv`.

| Cas | Réponse HTTP v0 | Résultat v0 | Compté dans S3 |
|---|---|---|---|
| Inscription comptable avec un mauvais code | 400 | refusé | oui |
| Inscription comptable sans code | 400 | refusé | oui |
| Jeton signé avec une autre clé | 403 | refusé | oui |
| Jeton expiré (signé avec la bonne clé) | 403 | refusé | oui |
| Jeton sans `exp` (signé avec la bonne clé) | 403 | refusé | oui |
| *Contrôle* : inscription comptable avec le code écrit en dur `"abcd"` | 201 | **accepté** | non |
| *Contrôle* : sans jeton | 403 | refusé | non |
| *Contrôle* : jeton valide (obtenu par `/api/auth/login`) | 200 | accepté | non |

**Valeur v0 :** **5 / 5 refus = 100 %** (seuil v1 : 100 %). Les contrôles confirment que le test fonctionne : la route
refuse sans jeton et accepte un jeton valide.

**Interprétation :**
- Les vérifications d'authenticité **existent déjà** à v0 : mauvais code comptable, absence de code, jeton falsifié,
  expiré ou sans date d'expiration sont refusés.
- Mais le contrôle du code comptable ne protège rien : la seule valeur acceptée, `"abcd"`, est **écrite dans le code
  source public** (section 5). N'importe qui peut donc créer un compte comptable (contrôle : HTTP 201). Le défaut S3
  de v0 est le **secret en dur**, pas l'absence de vérification.
- Les jetons refusés le sont avec un **403** (pas un 401) : la réponse ne distingue pas « non authentifié » de
  « non autorisé ». Constat à noter, sans seuil dans le contrat.
- Le refus ne vient pas d'une vérification prévue dans le code, mais d'une **exception non gérée** dans le filtre JWT
  (`JwtAuthenticationFilter.java`, lignes 40 et 44 : appels à `JwtUtil.extractUserName` et `isTokenValid`), visible dans les journaux de l'API pendant
  les tests :

  | Cas | Exception levée par l'API v0 |
  |---|---|
  | Jeton signé avec une autre clé | `io.jsonwebtoken.security.SignatureException` (`JwtUtil.java:60`) |
  | Jeton expiré | `io.jsonwebtoken.ExpiredJwtException` (`JwtUtil.java:60`) |
  | Jeton sans `exp` | `java.lang.NullPointerException` : `extractExpiration` renvoie `null` (`JwtUtil.java:52`) |

  L'exception remonte jusqu'au conteneur de servlets, qui renvoie une erreur ; le résultat est un refus, mais par
  accident. Le cas « sans `exp` » est le plus fragile : un `NullPointerException` signale un cas que le code n'a pas
  prévu. En Improve, le filtre devra attraper ces erreurs et répondre 401.

**Limites :**
- Le contrat nomme l'outil **JUnit + MockMvc** pour les deux mesures d'authenticité. La mesure v0 a été faite par
  requêtes HTTP (script Python) sur l'application lancée : la valeur est la même que celle qu'aurait donnée un test
  (le code HTTP renvoyé par v0), mais l'outil est différent. Les tests JUnit seront écrits en Improve et serviront à
  la mesure v1 ; ils rejoueront les mêmes 5 cas.
- Le script crée des comptes `@mesure.test` dans la base MongoDB locale de mesure.

---

## 7. Récapitulatif S3 (v0)

| Mesure du contrat | Valeur v0 | Seuil v1 | Atteint à v0 ? |
|---|---|---|---|
| Secrets écrits en dur (code + historique) | **1** (Gitleaks) ; 0 vu par SonarQube | 0 | non |
| Inscription comptable sans code valide refusée | **2 / 2 = 100 %** | 100 % | oui |
| JWT mal signé ou expiré refusé | **3 / 3 = 100 %** | 100 % | oui |
