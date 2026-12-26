# Mesures v0 — DomiAffaire

Version mesurée : tag **`v0-baseline`** (commit `84216f3`), sans aucune modification du code de l'application.
Ce dossier contient toutes les mesures de la phase Measure : la valeur de départ de chaque mesure du contrat
(`docs/contrat-qualite.md`), les 3 familles de métriques (ISO 5055, orientée objet, web), les métriques DORA et les
défauts reproduits. Les mêmes mesures seront refaites sur `v1-final` (dossier `docs/mesures/v1/`).

## 1. Protocole commun (répétabilité)

| Élément | Valeur |
|---|---|
| Code | `v0-baseline`, dans un dossier à part (`git worktree`, `git archive`) ou pris au tag par Docker ; jamais modifié |
| SonarQube | Community Build **26.10.0.133078** (image `sonarqube:26.10.0.133078-community`, PostgreSQL 17), mode MQR ; service `sonarqube` du `compose.yaml` : `docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube` (sans le nom du service, la commande lance aussi l'application v0 ; avant l'action 15 : `docker compose --profile sonarqube up -d`) |
| Profil SonarQube | `DomiAffaire` = *Sonar way comprehensive* (remplace « Sonar way » dans 26.10) + S1200 (max 20), S104 (max 750 Java ; 1000 TS, valeur par défaut), S1541 (seuil 20) ; exports XML dans `securite/sonarqube-profil/`, `sonarqube/` et `iso5055/profil-sonarqube/` |
| Analyse Maven (API) | `org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar` (version de l'export de référence ; à écrire dans la commande, en v0 comme en v1) |
| Base de données | `mongo:6.0` |
| Environnement de l'application | `compose.yaml` à la racine, paramètres de v0 dans `infra/env/v0.env` : `docker compose --env-file .env --env-file infra/env/v0.env up --build -d` (API :8080, client :4200 ; sans fichier `.env`, si `JWT_SECRET` est défini sur le poste : `docker compose --env-file infra/env/v0.env up --build -d`). Avant l'action 15 : `docker compose up --build`, qui lance maintenant la version actuelle |
| Refaire toutes les mesures | Dans un **clone normal** du dépôt, pas dans un `git worktree` (le fichier `.git` d'un worktree pointe vers un chemin du poste, introuvable dans le conteneur : `git archive` échoue). Lancer d'abord v0 et SonarQube (commandes ci-dessus). Sur un serveur SonarQube neuf, donner `SONAR_ADMIN_PASSWORD` en variable d'environnement (sinon le mot de passe admin est tiré au hasard et perdu, et le serveur ne peut plus être préparé sans jeton). Puis `docker compose --env-file .env --env-file infra/env/v0.env run --rm analyse` (lance chaque `scripts/analyse-*.sh`, outils à version fixe ; sans `infra/env/v0.env`, les tests HTTP sur l'API sont sautés) ; chaque script compare ses chiffres avec ce dossier et écrit « identique » ou « DIFFÉRENT » |
| Référence en cas d'écart SonarQube | l'export de Rihab (`sonarqube/`) |

Un seul membre par mesure : chacun a mesuré son périmètre, avec ses commandes écrites dans son rapport.

## 2. Synthèse : mesures du contrat, v0 face au seuil v1

| ID | Mesure | Valeur v0 | Seuil v1 | Atteint à v0 ? |
|---|---|---|---|---|
| M1 | Classes couplées à plus de 20 classes (S1200) | 4 | 0 | non |
| M1 | Fichiers de plus de 750 lignes (S104) | 1 | 0 | non |
| M1 | Classes avec plus de 7 niveaux d'héritage (DIT) | 0 | 0 | oui |
| M2 | Lignes dupliquées | API 8,8 % ; client 10,0 % (tout le code) | ≤ 3 % sur le nouveau code | pas de nouveau code à v0 |
| M3 | `System.out` / `System.err` (S106) et `printStackTrace` (S4507) | 5 + 2 = 7 | 0 | non |
| M3 | `console.*` dans le client (ESLint `no-console`) | 152 (142 `console.log` + 10 `console.error`) | 0 | non |
| M3 | Méthodes de complexité cognitive > 15 (S3776) | API 1 ; client 1 | 0 | non |
| M3 | Méthodes de complexité cyclomatique > 20 (S1541) | API 0 ; client 0 | 0 | oui |
| M4 | Ratio de dette technique | API 2,9 % (A) ; client 0,2 % (A) | < 5 % (note A) | oui |
| M4 | `any` dans le code TypeScript nouveau ou modifié | 405 dans tout le client | 0 | pas de nouveau code à v0 |
| M5 | Couverture du nouveau code | pas de valeur (première analyse) | ≥ 80 % | — |
| M5 | Couverture du package `services` | 0 % | ≥ 60 % | non |
| M5 | Nombre de tests (et en échec) | 0 test | ≥ 5 unitaires + 2 d'intégration ; 0 en échec | non |
| S1 | Lectures interdites refusées (liste L1) | 0 / 4 | 4 / 4 | non |
| S1 | Vulnérabilités SonarQube ; hotspots revus | API 4 (note D), client 6 (note E) ; 0 hotspot, % non calculable | 0 (note A) ; 100 % | non ; non mesurable dans 26.10 |
| S2 | Routes qui refusent de modifier la ressource d'un autre | 0 / 13 | 13 / 13 | non |
| S3 | Secrets écrits en dur (code + historique) | 1 | 0 | non |
| S3 | Inscriptions comptables sans code valide refusées | 2 / 2 = 100 % | 100 % | oui |
| S3 | Jetons JWT mal signés ou expirés refusés | 3 / 3 = 100 % | 100 % | oui |
| S4 | Vulnérabilités CVSS ≥ 9 avec correctif depuis plus d'un mois | **22** (API 18 ; client 4) | 0 | non |
| S4 | Vulnérabilités sans délai de correction écrit | 360 (99 API + 261 client, en alertes uniques) | 0 | non |
| S4 | Appels actifs à `bypassSecurityTrustHtml` | 2 | 0 | non |

## 3. Tableau détaillé

| Métrique | Type | Valeur v0 | Outil | Commande | Ce que ça veut dire | Responsable |
|---|---|---|---|---|---|---|
| M1 Classes couplées à plus de 20 classes (S1200) | Mesure du contrat ISO 25010 (Modularité) | **4 classes** (seuil v1 : 0) | SonarQube 26.10.0.133078, profil DomiAffaire | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S1200` | `DomiAffaireServiceImpl` dépend de 65 classes : un changement ailleurs peut l'obliger à changer | Rihab |
| M1 Fichiers de plus de 750 lignes (S104) | Mesure du contrat ISO 25010 (Modularité) | **1 fichier** (seuil v1 : 0) ; client : 0 fichier TS > 1000 lignes | SonarQube 26.10.0.133078 | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S104` | `DomiAffaireServiceImpl` : 1 396 lignes de code et 14 repositories, elle gère trop de sujets | Rihab |
| M1 Classes avec plus de 7 niveaux d'héritage (DIT) | Mesure du contrat ISO 25010 (Modularité) | **0 classe** (seuil v1 : 0) ; DIT max = 3 | CK, commit 8a1ef91 | `java -jar ck-0.7.1-SNAPSHOT-jar-with-dependencies.jar ../v0/api/src/main/java false 0 false docs/mesures/v0/oo/` | L'héritage n'est pas un problème : le seuil est déjà atteint | Rihab |
| M2 Lignes dupliquées | Mesure du contrat ISO 25010 (Réutilisabilité) | API **8,8 %** ; client **10,0 %** (tout le code) | SonarQube 26.10.0.133078 | `api/measures/component?metricKeys=duplicated_lines_density,…` | 80 % des copies de l'API sont dans 4 contrôleurs : le même `try/catch` est répété. Seuil v1 : ≤ 3 % sur le nouveau code | Rihab |
| M3 `System.out` / `System.err` (S106) et `printStackTrace` (S4507) | Mesure du contrat ISO 25010 (Analysabilité) | **5 + 2 = 7** (seuil v1 : 0) | SonarQube 26.10.0.133078, profil DomiAffaire | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S106,java:S4507` | L'API écrit sur la sortie standard au lieu d'un logger : pas de niveau ni de contexte pour analyser une panne. Le `grep` du contrat (24) compte aussi 17 lignes en commentaire | Firas |
| M3 Appels `console.*` dans le client | Mesure du contrat ISO 25010 (Analysabilité) | **152** = 142 `console.log` + 10 `console.error` (seuil v1 : 0) | ESLint 8.57.1, règle `no-console` | `eslint --no-eslintrc -c outils/eslint-mesure/.eslintrc.json … "src/**/*.ts"` | `no-console` compte tous les appels à `console`, pas seulement `console.log`. Le `grep` du contrat (167) compte aussi 25 lignes en commentaire | Firas |
| M3 Méthodes de complexité cognitive > 15 (S3776) | Mesure du contrat ISO 25010 (Analysabilité) | API **1** (`DeadlineServiceImpl`, 18) ; client **1** (`auth.service.ts`, 17) (seuil v1 : 0) | SonarQube 26.10.0.133078 | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S3776` (et `typescript:S3776` sur `domiaffaire-web-v0`) | Peu de méthodes très imbriquées : la difficulté de lecture vient surtout de la taille des classes (M1) | Firas |
| M3 Méthodes de complexité cyclomatique > 20 (S1541) | Mesure du contrat ISO 25010 (Analysabilité) | API **0** ; client **0** (seuil v1 : 0) | SonarQube 26.10.0.133078 (S1541, seuil 20) | `api/issues/search?…&rules=java:S1541` (et `typescript:S1541`) | Seuil déjà atteint | Firas |
| M4 Ratio de dette technique | Mesure du contrat ISO 25010 (Modifiabilité) | API **2,9 %** (A) ; client **0,2 %** (A) (seuil v1 : < 5 %) | SonarQube 26.10.0.133078 | `api/measures/component?component=domiaffaire-api-v0&metricKeys=sqale_debt_ratio,sqale_rating,…` (et `domiaffaire-web-v0`) | Seuil atteint, mais le 0,2 % du client est tiré vers le bas par 37 013 lignes, dont de gros fichiers CSS copiés | Firas |
| M4 `any` dans le code TypeScript | Mesure du contrat ISO 25010 (Modifiabilité) | **405** dans tout le client (seuil v1 : 0 sur le code nouveau ou modifié) | typescript-eslint 5.62.0 (`no-explicit-any`) ; `grep` | `grep -rEo ':\s*any\b\|<any>\|as any\|any\[\]' --include=*.ts src \| wc -l` | Les deux outils donnent 405 : le compilateur ne contrôle pas les types à ces endroits | Firas |
| M5 Nombre de tests (et en échec) | Mesure du contrat ISO 25010 (Testabilité) | **0 test** | Maven Surefire 3.0.0 | `cd api && ./mvnw -B test` sur le commit `04b07b9` (outillage seul) | Rien n'est vérifié automatiquement : chaque changement se teste à la main | Ines |
| M5 Couverture du package `services` | Mesure du contrat ISO 25010 (Testabilité) | **0 %** (1 202 lignes sur 1 202 non testées) ; SonarQube : 0,0 % | JaCoCo 0.8.11 ; SonarQube 26.10 | même commit : `java -javaagent:<agent JaCoCo 0.8.11>=destfile=target/jacoco.exec -version` puis `./mvnw -B jacoco:report` (voir `tests/m5-v0.md`) | Aucune ligne de la logique métier n'est testée. Seuil v1 : 60 % | Ines |
| M5 Couverture du nouveau code | Mesure du contrat ISO 25010 (Testabilité) | **pas de valeur** (première analyse) | SonarQube 26.10 | analyse de l'étape 5.5 (case « Coverage on New Code ») | Se mesurera sur le code de la phase Improve. Seuil v1 : 80 % | Ines |
| S1 Lectures interdites refusées (liste L1) | Mesure du contrat ISO 25010 (Confidentialité), par tests | **0 / 4** | JUnit 5 + Spring Boot Test + Testcontainers 1.18.3 | `cd api && ./mvnw -B test` sur `test/mesure-v0-ines` (classe `S1ConfidentialiteTest`) | Sans compte, on lit tous les utilisateurs avec le hash de leur mot de passe | Ines |
| S1 Vulnérabilités et note de sécurité | Mesure du contrat ISO 25010 (Confidentialité), par SonarQube | API **4**, note **D** ; client **6**, note **E** | SonarQube 26.10.0.133078 | `api/measures/component?component=domiaffaire-api-v0&metricKeys=vulnerabilities,security_rating,…` (même chose avec `domiaffaire-web-v0`) | La pire : 2 BLOCKER côté client (`bypassSecurityTrustHtml`) | Ines |
| S1 Hotspots et % revus | Mesure du contrat ISO 25010 (Confidentialité), par SonarQube | **0** hotspot ; % **non calculé** | SonarQube 26.10 | idem | Les hotspots sont dépréciés dans SonarQube 26.10 : ce seuil ne se mesure plus | Ines |
| S2 Routes qui refusent de modifier les données d'un autre | Mesure du contrat ISO 25010 (Intégrité), par tests | **0 / 13** | JUnit 5 + Spring Boot Test + Testcontainers 1.18.3 | `cd api && ./mvnw -B test` sur `test/mesure-v0-ines` (classe `S2IntegriteTest` ; témoin `TemoinSecuriteTest`) | Un client peut supprimer le compte d'un autre client. Seul le rôle est vérifié | Ines |
| S3 Secrets écrits en dur (code + historique) | Mesure du contrat ISO 25010 (Authenticité) | **1** (Gitleaks, règle `code-acces-en-dur`) ; règles par défaut : 0 ; SonarQube CWE-798 : 0 (API) et 0 (client) | Gitleaks 8.30.1 + `.gitleaks.toml` ; SonarQube 26.10.0.133078 | `gitleaks detect --source . --log-opts=v0-baseline --config .gitleaks.toml --redact --report-format json` ; `api/issues/search?componentKeys=domiaffaire-api-v0&cwe=798` | Le code d'inscription des comptables est dans le code source public : n'importe qui peut créer un compte comptable. Seuil v1 : 0 | Wassim |
| S3 Inscription comptable sans code valide refusée | Mesure du contrat ISO 25010 (Authenticité), par requêtes HTTP | **2 / 2 = 100 %** (contrôle : le code écrit en dur est accepté, HTTP 201) | Python 3.12.3 (bibliothèque standard), API v0 lancée | `python s3_tests_v0.py` (dans `securite-tests/s3/`) | Le contrôle existe, mais il ne protège rien tant que le code est public. Seuil v1 : 100 % | Wassim |
| S3 Jeton JWT mal signé ou expiré refusé | Mesure du contrat ISO 25010 (Authenticité), par requêtes HTTP | **3 / 3 = 100 %** (autre clé, expiré, sans `exp` : 403) | idem | idem | Refus obtenu, mais par une exception non gérée dans le filtre JWT. Seuil v1 : 100 % | Wassim |
| S4 Vulnérabilités CVSS ≥ 9 avec correctif sorti depuis plus d'un mois | Mesure du contrat ISO 25010 (Résistance) | API **18** ; client **4** (la 5e alerte a un correctif de 21 jours) ; total **22** | Trivy 0.77.0 (API) ; npm audit (npm 10.8.2) | `trivy fs --scanners vuln --offline-scan --format json` sur `api/` ; `npm audit --json --package-lock-only` dans le client ; `scripts/s4_cvss9.py` (date du correctif) | Presque toutes viennent de Tomcat 10.1.19 et Spring 6.0 / Security 6.1, donc de Spring Boot 3.1.10. Seuil v1 : 0 | Wassim |
| S4 Vulnérabilités sans délai de correction écrit | Mesure du contrat ISO 25010 (Résistance) | **360** (99 vulnérabilités API + 261 alertes uniques client ; les 155 sont des paquets) | idem | idem | Aucun document ne fixe de délai de correction à v0. Seuil v1 : 0 | Wassim |
| S4 Appels actifs à `bypassSecurityTrustHtml` | Mesure du contrat ISO 25010 (Résistance) | **2** actifs (+ 6 en commentaire) | `grep` | `grep -rn "bypassSecurityTrustHtml" web-client-07-06-2024/src` | La protection XSS d'Angular est coupée sur 2 contenus affichés. Seuil v1 : 0 | Wassim |
| S4 Vulnérabilités par niveau (info) | Information (pas de seuil) | API : 12 critiques, 38 hautes, 36 moyennes, 13 basses ; client : 11, 48, 83, 13 | idem | idem | Base de comparaison pour v1 | Wassim |
| ISO 5055 Sécurité | Famille ISO 5055 | API **2** (0,36 par 1 000 lignes) ; client **17** (0,46) | `sonarqube-iso5055` eeeb61f + SonarQube 26.10 | `python iso5055_report.py --project domiaffaire-api-v0 --details --json iso5055-api-v0.json` puis `python scripts/iso5055_compter.py --outil iso5055-api-v0.json --cwes iso5055-cwes.json` (même chose avec `domiaffaire-web-v0`) | Client : 15 fonctions dépassées (CWE-477) + 2 failles XSS (CWE-79). Seuil v1 : 0 nouveau | Ines |
| ISO 5055 Maintenabilité | Famille ISO 5055 | API **2** ; client **0** | idem | idem | 0 ne veut pas dire propre : SonarQube a peu de règles pour ces CWE (5 et 4 sur 29) | Ines |
| ISO 5055 Fiabilité et Performance (info) | Famille ISO 5055 | API **46** (8,24) et **0** ; client 0 et 0 | idem | idem | 46 endroits où l'API peut planter sur une valeur `null` (CWE-476). Hors contrat | Ines |
| OO Couplage moyen / max (CBO) | Famille orientée objet | moyenne 6,34 ; max 78 | CK, commit 8a1ef91 | même commande CK | La plupart des classes sont petites ; une seule classe concentre le couplage | Rihab |
| OO Complexité moyenne / max (WMC) | Famille orientée objet | moyenne 6,50 ; max 206 | CK | même commande CK | Max dans `DomiAffaireServiceImpl`, puis `AdminController` (157) | Rihab |
| OO Taille moyenne / max (LOC) | Famille orientée objet | moyenne 29,81 ; max 1 179 | CK | même commande CK | Même classe en tête que pour S104 | Rihab |
| Web Lighthouse (5 pages) | Famille web | Performance : accueil **28**, inscription 69, domiciliation 72, blog 62, espace client 62 ; bonnes pratiques 73 sur les 3 pages client | Lighthouse 13.7.0, desktop, 1 passage, Chrome 158, `ng serve` | `node outils/lighthouse-mesure/lh-connecte.mjs docs/mesures/v0/web/lighthouse <pages>` | Accueil : CLS 0,495 et 670 ms de blocage ; pages client : erreurs JavaScript dans la console | Firas |
| Web axe (5 pages) | Famille web | 4 à 9 règles violées par page ; au moins 1 critique sur chaque page ; aucune page avec `<h1>` ni `<main>` | axe-core 4.14.1 (via `@axe-core/puppeteer`) | `node outils/lighthouse-mesure/axe-pages.mjs docs/mesures/v0/web/axe <pages>` | Images sans texte alternatif (4 pages), boutons sans nom (inscription) : un lecteur d'écran ne peut pas les décrire | Firas |
| Build de production Angular | Famille web | **échec** : 3 budgets de style dépassés (87,74 kB, 49,20 kB, 47,15 kB pour une limite de 4 kB) | Angular CLI 15.2.11 | `npx ng build --configuration production` | v0 ne peut pas être livrée en configuration de production ; `home` et `footer` contiennent la même feuille de style | Firas |
| DORA Fréquence de déploiement | Métrique de processus (DORA) | **≈ 1 par mois** (estimée) ; niveau DORA 2024 : faible | témoignage du développeur du PFE | — | 4 mises en service en ≈ 4 mois, à la main | Wassim |
| DORA Délai de mise en production | Métrique de processus (DORA) | **médiane ≈ 2 semaines** (de quelques jours à ≈ 1 mois, estimé) ; niveau DORA 2024 : moyen | idem | — | Une modification n'arrive en « production » qu'à la démonstration suivante | Wassim |
| DORA Taux d'échec des changements | Métrique de processus (DORA) | **25 %** (1 / 4, estimé) ; entre élevé (20 %) et faible (40 %) | idem | — | Les erreurs se découvrent pendant la démonstration | Wassim |
| DORA Temps de rétablissement | Métrique de processus (DORA) | **< 1 heure** (estimé, 1 incident) ; niveau DORA 2024 : élite | idem | — | Rapide, mais seulement sur le PC du développeur | Wassim |

## 4. Défauts reproduits sur v0

| Défaut (signalé au questionnaire) | Résultat | Cause | Rapport | Responsable |
|---|---|---|---|---|
| Bouton sans effet dans la liste des consultations | **confirmé** | Print, Filters et Search n'ont aucune méthode Angular derrière ; même code dans les 4 pages de la liste | `defauts/bouton-consultations.md` | Rihab |
| Erreur à l'envoi de la demande de domiciliation | **confirmé** | CIN commençant par 0 accepté par le formulaire mais refusé par l'API (400) ; fichier > 10 Mo sans contrôle, message « An error occurred: true » | `defauts/defaut-envoi-domiciliation-v0.md` | Wassim |
| Page blanche ou chargement sans fin sur le blog | **confirmé en partie** : page blanche oui, chargement sans fin non | Aucun message « aucun blog » ni message d'erreur : une liste vide ou une réponse 404 de l'API donnent une page blanche (l'erreur va seulement dans la console) | `defauts/blog.md` | Firas |

## 5. Écarts et constats communs

- **Profil « Sonar way » :** il n'existe plus dans SonarQube 26.10 ; *Sonar way comprehensive* le remplace (documentation
  SonarSource). Le profil `DomiAffaire` en est une copie figée, réutilisée pour v1.
- **S1148 (`printStackTrace`) :** la règle n'existe pas dans SonarQube 26.10 ; `printStackTrace` est signalé par
  java:S4507, déjà actif.
- **Hotspots :** dépréciés dans SonarQube 26.10 (0 hotspot, API des hotspots vide en mode MQR). Le seuil « 100 % des
  hotspots revus » ne se mesure plus tel quel.
- **Profil TypeScript :** celui de Rihab a une règle de plus (442 contre 441 : typescript:S106, `console.log`). Aucune
  valeur de M1 ni de M2 ne change ; la référence reste l'export de Rihab.
- **`npm ci` :** il échoue sur v0 sans `--legacy-peer-deps` (`@tinymce/tinymce-angular` 8 demande Angular ≥ 16).
- **Build de production Angular :** il échoue sur le budget de style ; l'image Docker v0 du client utilise la
  configuration `development`.
- **Chiffres du contrat obtenus par `grep` :** « 24 » (S106 + S1148) et « 167 » (`console.log`) comptent aussi les
  lignes en commentaire. Les outils ne comptent que le code actif : 7 (S106 + S4507) et 142 `console.log`. La règle
  `no-console` donne 152, car elle compte tous les appels à `console` (142 `log` + 10 `error`).
- **Image `sonarsource/sonar-scanner-cli` :** son script de démarrage échoue (`exec format error`) ; l'analyse du
  client se lance avec `--entrypoint sonar-scanner -w /usr/src`.
- **Filtre JWT :** un jeton mal formé, mal signé, expiré ou sans `exp` est refusé (403) par une exception non gérée,
  au lieu d'un 401.
- **Règles différentes entre client et API :** mot de passe (caractère spécial exigé seulement par le client) et CIN
  (commençant par 0 accepté seulement par le client).

## 6. Contenu du dossier

```
docs/mesures/v0/
├── README.md               ce fichier
├── partie-ines.md          M5, S1, S2, ISO 5055                    (Ines)
├── partie-rihab.md         M1, M2, orientée objet, défaut          (Rihab)
├── partie-wassim.md        S3, S4, DORA, défaut, Docker            (Wassim)
├── partie-firas.md         M3, M4, web, défaut                     (Firas)
├── tests/                  M5                                      (Ines)
├── securite-tests/s1/ s2/  S1, S2                                  (Ines)
├── iso5055/                famille ISO 5055 ; profil-sonarqube/    (Ines)
├── sonarqube/              M1, M2 (export de référence)            (Rihab)
├── oo/                     famille orientée objet (CK)             (Rihab)
├── securite/               S3, S4                                  (Wassim)
├── securite-tests/s3/      tests HTTP S3                           (Wassim)
├── web/                    M3, M4, Lighthouse, axe, build Angular  (Firas)
├── dora.md                 DORA                                    (Wassim)
├── defauts/                défauts reproduits                      (Rihab, Wassim, Firas)
└── questionnaire-reponses.csv   réponses brutes du questionnaire (phase Define)
```
