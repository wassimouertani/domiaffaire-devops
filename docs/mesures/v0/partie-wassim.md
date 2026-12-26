# Phase Measure : partie de Wassim Ouertani (S3, S4, DORA, défaut domiciliation, environnement Docker)

Cette page sert au chapitre Measure du rapport et au tableau `docs/mesures/v0/README.md`.
Version mesurée : tag `v0-baseline` (commit `84216f3`). Rien n'a changé dans le code de l'application.

Détails et fichiers bruts :
- S3 : `securite/S3-authenticite-v0.md` (SonarQube, Gitleaks, tests HTTP `securite-tests/s3/`)
- S4 : `securite/S4-resistance-v0.md` (`npm-audit-v0.json`, `trivy-api-v0.json`)
- DORA : `dora.md`
- Défaut « erreur à l'envoi de la demande de domiciliation » : `defauts/defaut-envoi-domiciliation-v0.md`

Pour tout refaire : `docker compose --env-file .env --env-file infra/env/v0.env run --rm analyse scripts/analyse-wassim.sh`
(commande depuis l'action 15). À la fin, le script compare chaque
chiffre avec les fichiers de ce dossier et écrit « identique » ou « DIFFÉRENT ». La partie CWE-798 demande
`SONAR_TOKEN`, et les tests HTTP S3 demandent l'API v0 lancée (`docker compose --env-file .env --env-file infra/env/v0.env up -d`) et `JWT_SECRET`.

## Lignes pour le tableau du README

| Métrique | Type | Valeur v0 | Outil | Commande | Ce que ça veut dire | Responsable |
|---|---|---|---|---|---|---|
| S3 Secrets écrits en dur (code + historique) | Mesure du contrat ISO 25010 (Authenticité) | **1** (Gitleaks, règle `code-acces-en-dur`) ; règles par défaut : 0 ; SonarQube CWE-798 : 0 (API) et 0 (client) | Gitleaks 8.30.1 + `.gitleaks.toml` ; SonarQube 26.10.0.133078 | `gitleaks detect --source . --log-opts=v0-baseline --config .gitleaks.toml --redact --report-format json` ; `curl -u "$SONAR_TOKEN:" ".../api/issues/search?componentKeys=domiaffaire-api-v0&cwe=798"` | Le code d'inscription des comptables (`"abcd"`) est dans le code source public : n'importe qui peut créer un compte comptable. Seuil v1 : 0 | Wassim |
| S3 Inscription comptable sans code valide refusée | Mesure du contrat ISO 25010 (Authenticité), par requêtes HTTP | **2 / 2 = 100 %** (contrôle : le code `"abcd"` est accepté, HTTP 201) | Python 3.12.3 (bibliothèque standard), API v0 lancée | `python s3_tests_v0.py` (dans `securite-tests/s3/`) | Le contrôle existe, mais il ne protège rien tant que le code est public. Seuil v1 : 100 % | Wassim |
| S3 Jeton JWT mal signé ou expiré refusé | Mesure du contrat ISO 25010 (Authenticité), par requêtes HTTP | **3 / 3 = 100 %** (autre clé, expiré, sans `exp` : 403) | idem | idem | Refus obtenu, mais par une exception non gérée dans le filtre JWT (voir plus bas). Seuil v1 : 100 % | Wassim |
| S4 Vulnérabilités CVSS ≥ 9 avec correctif sorti depuis plus d'un mois | Mesure du contrat ISO 25010 (Résistance) | API **18** ; client **4** (la 5e alerte a un correctif de 21 jours) ; total **22** | Trivy 0.77.0 (API) ; npm audit (npm 10.8.2) | `trivy fs --scanners vuln --offline-scan --format json` sur `api/` ; `npm audit --json --package-lock-only` dans le client ; `scripts/s4_cvss9.py` (date du correctif) | Presque toutes viennent de Tomcat 10.1.19 et Spring 6.0 / Security 6.1, donc de Spring Boot 3.1.10. Seuil v1 : 0 | Wassim |
| S4 Vulnérabilités sans délai de correction écrit | Mesure du contrat ISO 25010 (Résistance) | **360** (99 vulnérabilités API + 261 alertes uniques client ; les 155 sont des paquets) | idem | idem | Aucun document ne fixe de délai de correction à v0. Seuil v1 : 0 | Wassim |
| S4 Appels actifs à `bypassSecurityTrustHtml` | Mesure du contrat ISO 25010 (Résistance) | **2** actifs (+ 6 en commentaire) | `grep` | `grep -rn "bypassSecurityTrustHtml" web-client-07-06-2024/src` | La protection XSS d'Angular est coupée sur 2 contenus affichés. Seuil v1 : 0 | Wassim |
| S4 Vulnérabilités par niveau (info) | Information (pas de seuil) | API : 12 critiques, 38 hautes, 36 moyennes, 13 basses ; client : 11, 48, 83, 13 | idem | idem | Base de comparaison pour v1 | Wassim |
| DORA Fréquence de déploiement | Métrique de processus (DORA) | **≈ 1 par mois** (estimée) ; niveau DORA 2024 : faible | témoignage du développeur du PFE | — | 4 mises en service en ≈ 4 mois, à la main | Wassim |
| DORA Délai de mise en production | Métrique de processus (DORA) | **médiane ≈ 2 semaines** (de quelques jours à ≈ 1 mois, estimé) ; niveau DORA 2024 : moyen | idem | — | Une modification n'arrive en « production » qu'à la démonstration suivante | Wassim |
| DORA Taux d'échec des changements | Métrique de processus (DORA) | **25 %** (1 / 4, estimé) ; entre élevé (20 %) et faible (40 %) | idem | — | Les erreurs se découvrent pendant la démonstration | Wassim |
| DORA Temps de rétablissement | Métrique de processus (DORA) | **< 1 heure** (estimé, 1 incident) ; niveau DORA 2024 : élite | idem | — | Rapide, mais seulement sur le PC du développeur | Wassim |
| Défaut « erreur à l'envoi de la demande de domiciliation » | Défaut reproduit | **confirmé** (2 causes) | navigateur (Chrome, Network) + lecture du code | étapes dans `defauts/defaut-envoi-domiciliation-v0.md` | CIN commençant par 0 accepté par le formulaire mais refusé par l'API (400) ; fichier > 10 Mo sans contrôle, message « An error occurred: true » | Wassim |

## Texte pour le chapitre Measure

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, sans changer le code de l'application. Pour
SonarQube, j'ai utilisé le profil d'équipe `DomiAffaire` (Sonar way comprehensive + S1200, S104, S1541) dans
SonarQube 26.10, exporté dans `securite/sonarqube-profil/`. Comme SonarQube ne trouve pas le code comptable écrit en
dur (valeur courte, sans forme de clé), j'ai ajouté Gitleaks avec une règle dédiée, gardée pour v1 et pour la CI.
Pour les deux contrôles d'authenticité, j'ai écrit un script qui envoie des requêtes à l'API lancée : il **constate**
la réponse de v0 (accepté ou refusé), avec des cas de contrôle pour vérifier que le test lui-même fonctionne (sans
jeton : refusé ; jeton valide : accepté). Pour les dépendances, j'ai pris `npm audit` pour le client et un seul outil
pour l'API (Trivy), gardé pour v1 avec la même version. Le critère du contrat est le score CVSS v3 ≥ 9, pas le niveau
« critique » des outils. Pour DORA, le dépôt ne contient qu'un commit : les valeurs sont estimées à partir du
témoignage du développeur du PFE. Enfin, j'ai préparé l'environnement Docker de mesure (`compose.yaml` : API,
client, MongoDB 6.0, construits depuis le tag `v0-baseline`) et le service `analyse`, qui refait les mesures de
chaque membre avec des outils à version fixe.

**Résultats.**
- S3 : 1 secret écrit en dur (seuil 0, non atteint) ; contrôles d'authenticité 2 / 2 et 3 / 3 (seuils atteints).
- S4 : 22 vulnérabilités CVSS ≥ 9 avec un correctif publié depuis plus d'un mois, 360 vulnérabilités sans
  délai écrit, 2 appels actifs à `bypassSecurityTrustHtml` (seuils non atteints).
- DORA : ≈ 1 déploiement par mois, délai médian ≈ 2 semaines, 25 % d'échec, rétablissement < 1 h (estimations ; niveaux DORA 2024 : faible, moyen, entre élevé et faible, élite).
- Défaut de la demande de domiciliation confirmé, avec deux causes.

**Limites.**
- Les tests S3 sont des requêtes HTTP sur l'application lancée, faites une fois ; les tests automatisés viennent en
  Improve.
- Trivy donne la date de publication de la CVE, pas celle de la version corrigée ; `npm audit` ne donne aucune date.
- `npm audit` et Trivy dépendent de la base de vulnérabilités du jour : en v1, noter la date et comparer avec prudence.
- `npm audit` compte aussi les outils de build, qui ne sont pas livrés en production.
- Les valeurs DORA v0 sont déclaratives (une source, de mémoire, 4 déploiements) ; les valeurs v1 viendront de traces
  (GitHub Actions, déploiements staging).

## Points à dire à l'équipe

- **Filtre JWT :** un jeton signé avec une autre clé, expiré ou sans `exp` est refusé (403), mais par une exception
  non gérée (`SignatureException`, `ExpiredJwtException`, et `NullPointerException` sans `exp`) au lieu d'un 401.
  Même constat qu'Ines.
- **Mot de passe :** le formulaire de connexion exige un caractère spécial, l'API non. Un compte créé par l'API sans
  caractère spécial ne peut pas se connecter depuis le client.
- **CIN :** le formulaire accepte un CIN qui commence par 0, l'API le refuse (cause 1 du défaut de domiciliation).
- **Build de production Angular :** il échoue sur le budget de style ; l'image Docker v0 du client utilise donc la
  configuration `development`.
- **`npm ci` :** il échoue sans `--legacy-peer-deps` (déjà signalé par Ines) ; c'est écrit dans le Dockerfile du client.
- **Service `analyse` :** SonarQube tourne à part (port 9000) ; passer `SONAR_TOKEN` et, pour les tests HTTP,
  lancer d'abord v0 (`docker compose --env-file .env --env-file infra/env/v0.env up -d`, commande depuis l'action 15).
