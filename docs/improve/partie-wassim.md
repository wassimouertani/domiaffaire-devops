# Phase Improve : partie de Wassim Ouertani (actions 3, 9, 10, 16, 17, 28, 29, 30 et sessions de l'action 25)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`) et part d'un défaut mesuré en phase 2. Pour chaque action : le défaut, ce qui a été
fait côté DevOps et côté Qualité, et la preuve dans le dépôt. Une action = une branche `feature/*` = une PR vers
`develop`, relue et commentée par un autre membre.

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche |
|---|---|---|---|---|
| 9 Secret en dur | S3 : 1 secret (Gitleaks) | Compromis gardé faute de temps (H8) | 0 secret | `feature/9-code-comptable` |
| 28 Contrôles d'authenticité non rejoués | S3 : 2 / 2 et 3 / 3, mesurés à la main | Aucun test automatisé (H3) | 2 / 2 et 3 / 3, rejoués à chaque PR | `feature/28-tests-s3` |
| 10 Contournement XSS | S4 : 2 `bypassSecurityTrustHtml` actifs (+ 6 en commentaire) | Pas de contrôle de sécurité automatique | 0 | `feature/10-xss` |
| 3 Dépendances de l'API | S4 : 18 vulnérabilités CVSS ≥ 9 (Trivy) | Spring Boot 3.1.10 jamais mis à jour | 0 | `feature/3-spring-boot` |
| 3 Dépendances du client et délais | S4 : 5 alertes CVSS ≥ 9 (`npm audit`) ; 360 vulnérabilités sans délai écrit | Aucune politique de correction écrite | 0 et 0 | `feature/3-dependances-client` |
| 17 Contrôles de sécurité absents du pipeline | S3 et S4 mesurés à la main seulement | Aucun contrôle de sécurité automatique | 2 jobs bloquants à chaque PR et chaque lundi (0 secret, total S4 = 0, 0 sans délai) | `feature/17-devsecops` |
| 29 Supervision | aucun endpoint de santé, aucun smoke test | Mise en service manuelle, sans vérification | `/actuator/health` (MongoDB comprise) ; smoke test 4 contrôles, code 1 si l'application ne répond pas | `feature/29-supervision` |
| 16 Livraison manuelle | DORA : ≈ 1 mise en service / mois, délai médian ≈ 2 semaines (estimé) | Aucun déploiement automatisé ni staging (H7) | Images versionnées sur GHCR, déploiement + smoke test à chaque fusion sur `main` ; retour arrière en 1 commande | `feature/16-deploiement-continu` |
| 25 Sessions de qualité en usage | U1 : 91 % ; U2 et U3 sans valeur v0 | Pas d'environnement stable (H7) | Mêmes données de départ et même scénario sur v0 et v1 ; U1 v1 93,3 %, U2 sans hausse significative, SUS v1 64,0 (**cible de 68 non atteinte**) ; données fragiles, voir les limites | `feature/25-sessions-usage` |
| 30 Documentation absente | Seulement le README par défaut d'Angular | Développeur seul, aucune documentation (H1) | `README.md` du projet, commandes rejouées depuis un clone neuf | `feature/30-readme` |

## Action 9 : le code d'inscription comptable (S3)

**Défaut.** À v0, le code demandé à l'inscription d'un comptable était écrit en dur (`"abcd"`,
`AuthServiceImpl.java:46`), dans un dépôt public : n'importe qui pouvait créer un compte comptable (HTTP 201).
En corrigeant, nous avons trouvé la même valeur dans le client web (`register.component.ts:346`), qui vérifiait le code
dans le navigateur. Gitleaks ne la comptait pas, car notre règle `code-acces-en-dur` ne lit que les fichiers Java. La
valeur v0 reste donc 1 : c'est un seul secret, écrit à deux endroits.

**DevOps (configuration externalisée, §4.4).**
- Le code est lu dans la variable d'environnement `ACCOUNTANT_SIGNUP_CODE`, décrite sans valeur dans `.env.example`.
  Chaque environnement a donc son propre code, et on peut le changer sans modifier ni recompiler l'application.
- Variable vide ou absente : toute inscription comptable est refusée. Un oubli de configuration bloque l'accès au lieu
  de l'ouvrir.
- Gitleaks signalait aussi 3 faux positifs dans `scripts/preparer-sonarqube.sh`, écrit après la mesure v0 : les
  identifiants d'usine `admin:admin` d'un SonarQube neuf, changés aussitôt par le script, et une variable. Ils sont
  exclus dans ce seul fichier. La mesure v0 rejouée avec cette configuration donne toujours 1.

**Qualité (Sécurité, Authenticité : ASVS 13.3.1, CWE-798).**
- Seule l'API décide. Le client web ne connaît plus la valeur attendue : il envoie le code et, en cas de refus, ramène
  l'utilisateur à l'étape du code avec un message.
- La comparaison se fait en temps constant (`MessageDigest.isEqual`) : le temps de réponse ne donne pas d'indice.
- Le code n'est plus enregistré dans le compte du comptable. À v0, il était gardé en clair dans la base, et rien ne le
  lisait.
- `AuthServiceImplTest` (11 cas, JUnit 5 et Mockito) : bon code accepté ; code faux, vide, absent ou `abcd` refusé ;
  variable non configurée, tout est refusé ; inscription d'un client inchangée. Le pipeline le rejoue à chaque PR.

**Résultat.**

| Mesure | v0 | Après l'action 9 | Cible |
|---|---|---|---|
| Secrets en dur (Gitleaks 8.30.1, `.gitleaks.toml`) | 1 | **0** (fichiers actuels et commits après `v0-baseline`) | 0 |
| Inscription comptable avec `abcd` | acceptée (201) | **refusée (400)** | refusée |

**Limite.** L'ancien code reste lisible dans le tag `v0-baseline`, la référence des mesures, que nous ne modifions pas.
Il est révoqué : il ne doit plus servir de valeur pour `ACCOUNTANT_SIGNUP_CODE`.

## Action 28 : les contrôles d'authenticité rejoués par la CI (S3)

**Défaut.** À v0, les 5 cas S3 étaient refusés (2 / 2 inscriptions comptables, 3 / 3 jetons JWT), mais mesurés à la main
avec un script : rien n'aurait signalé une régression. De plus, les jetons étaient refusés par accident. Le filtre JWT
ne prévoyait pas l'erreur : une exception non gérée remontait jusqu'au serveur (`SignatureException`,
`ExpiredJwtException`, et un `NullPointerException` pour un jeton sans date d'expiration).

**DevOps (tests automatisés dans le pipeline, §4.2 et §4.3).**
- `S3AuthenticiteIT` (JUnit 5, MockMvc, MongoDB dans un conteneur) est lancé par le job des tests d'intégration à chaque
  PR. Un seul cas accepté à tort fait échouer le pipeline et bloque la fusion.
- Aucun changement du pipeline : Failsafe lance déjà toutes les classes `*IT`.
- Aucun secret dans le test : la clé JWT vient du pipeline, le code comptable est tiré au hasard à chaque exécution.
- Le résultat brut (`s3.csv`) est publié avec l'artefact `tests-integration`.

**Qualité (Sécurité, Authenticité : contrat S3).**
- Les 5 cas comptés sont ceux de v0, avec l'outil prévu par le contrat (JUnit et MockMvc). Sept contrôles s'y ajoutent,
  hors du calcul : un jeton valide et le bon code doivent être **acceptés**, sinon « tout est refusé » ne prouverait
  rien ; l'ancien code `abcd`, un jeton illisible et le jeton d'un compte supprimé doivent être refusés.
- `JwtAuthenticationFilter` attrape l'erreur et laisse la requête continuer sans authentification : c'est Spring
  Security qui refuse. Le motif va dans le journal, jamais le jeton.
- `JwtUtil` traite un jeton sans date d'expiration comme expiré.
- Le refus reste un **403**. Le rapport S3 de v0 proposait un 401, mais le client web teste `403` à trois endroits :
  changer le code aurait cassé ses messages d'erreur.
- Effet utile : à v0, un jeton périmé bloquait aussi les pages publiques (403 sur `/api/visitors/...`). Elles répondent
  maintenant normalement (200), comme sans jeton.

**Le test détecte-t-il une régression ?** Vérifié en cassant le code exprès, de deux façons :

| Code modifié | Résultat du test |
|---|---|
| Jeton sans date d'expiration accepté | 1 échec sur 12 : 403 attendu, 200 obtenu |
| Filtre et `JwtUtil` d'avant l'action | 5 erreurs sur 12, avec les mêmes exceptions qu'à v0 |

**Résultat.**

| Mesure | v0 | Après l'action 28 | Cible |
|---|---|---|---|
| Inscriptions comptables sans code valide refusées | 2 / 2, à la main | **2 / 2, en CI** | 100 % |
| Jetons JWT mal signés, expirés ou sans `exp` refusés | 3 / 3, à la main | **3 / 3, en CI** | 100 % |
| Refus de jeton dus à une exception non gérée | 3 / 3 | **0 / 3** | - |

## Action 10 : le contournement de la protection XSS (S4)

**Défaut.** À v0, le client web appelait `bypassSecurityTrustHtml` à 2 endroits actifs (6 autres en commentaire). Cette
fonction dit à Angular de ne pas nettoyer un HTML : ici, le champ `details` d'une demande de consultation, écrit par
le client. L'éditeur de texte nettoie ce champ dans le navigateur, mais rien n'empêche d'envoyer la demande
directement à l'API. Un `<img src=x onerror=…>` déposé ainsi s'exécutait à l'ouverture des détails, dans la page
« Consultations » du client (CWE-79, XSS stocké). SonarQube classait ces 2 appels BLOCKER (`typescript:S6268`).
- Appel 1 : `consultation.component.ts`, utilisé à chaque ouverture des détails.
- Appel 2 : `sanitizeHtml()` dans `in-progress-consultations.component.ts`, qu'aucun template n'appelle. Les pages du
  comptable liaient déjà `details` sans contournement : Angular le nettoyait.

**DevOps (code du client, §4.2).**
- Le template lie directement `selectedConsultation.details` à `[innerHTML]` : Angular garde le texte mis en forme et
  retire ce qui peut exécuter du code (attributs `on…`, `<script>`, liens `javascript:`).
- `sanitizeHtml()`, les 6 appels en commentaire, les injections de `DomSanitizer` et les champs `sanitizedDetails`
  devenus inutiles sont retirés (35 lignes supprimées, 1 modifiée).
- Le build du client passe (`ng build --configuration development`) ; le pipeline le reconstruit à chaque PR.

**Qualité (Sécurité, Résistance : contrat S4, ASVS 5.3.3, CWE-79).**
- Un seul mécanisme de protection, celui du framework, au lieu d'une exception écrite à la main.
- Preuve par le comportement, pas seulement par le `grep` : la même demande piégée est affichée par le client v0
  puis par le client corrigé, avec la même API et les mêmes données. Seul le code du client change.
- Le script de preuve est dans le dépôt (`docs/improve/xss/deposer_consultation_xss.py`) : n'importe quel membre peut
  la refaire.

**Résultat.**

| Mesure | v0 | Après l'action 10 | Cible |
|---|---|---|---|
| Appels actifs à `bypassSecurityTrustHtml` (`grep -rn bypassSecurityTrustHtml web-client-07-06-2024/src`) | 2 (+ 6 en commentaire) | **0** (0 en commentaire) | 0 |
| `<img src=x onerror=alert(…)>` dans une demande de consultation | exécuté | **non exécuté**, texte en gras et en italique affiché | non exécuté |

**Limite.** L'API enregistre toujours le HTML tel qu'il est envoyé. La protection est faite à l'affichage, par
Angular : tout nouvel affichage de ce champ doit passer par une liaison Angular, jamais par `bypassSecurityTrustHtml`.

## Action 3 (partie API) : les dépendances de l'API (S4)

**Défaut.** À v0, Trivy trouvait 99 constats (94 CVE) dans les dépendances de l'API, dont **18 de score CVSS ≥ 9**,
toutes avec un correctif sorti depuis plus d'un mois. Presque toutes venaient de Tomcat 10.1.19 et de Spring 6.0 /
Security 6.1, donc de Spring Boot 3.1.10, jamais mis à jour. Le `pom.xml` gardait aussi des bibliothèques que le code
n'utilise pas : `jjwt` 0.9.1 (l'API utilise `jjwt` 0.11.5), 3 modules `springfox` (abandonné, aucune version depuis
2020), `google-api-client` et `android-json` (aucun import).

**Le risque principal : le format des dates.** Spring Boot 4 passe à Jackson 3, qui écrit par défaut les dates en
texte (`"2024-06-07T10:30:15"`). Le client Angular les lit en tableau (`const [year, month, day…]`) : ses dates
seraient cassées sans aucune erreur de compilation. Avant de toucher aux versions, un test fige donc le format actuel.

**Qualité (Sécurité, Résistance : contrat S4 ; Maintenabilité).**
- `FormatJsonDatesIT` (JUnit 5, MockMvc, MongoDB dans un conteneur) lit une FAQ et un profil par l'API :
  `LocalDateTime` doit sortir en tableau, `java.util.Date` en nombre (millisecondes). Commité **seul**, sur Spring
  Boot 3.1.10 : vert (2 / 2). Il n'utilise aucune classe de test déplacée par Spring Boot 4, il reste donc inchangé.
- Le test détecte bien le risque : sur Spring Boot 4, sans la configuration ci-dessous, il échoue 2 fois sur 2
  (`"2024-06-07T10:30:15"` au lieu d'un tableau, `"2000-01-01T00:00:00.000Z"` au lieu d'un nombre).
- Tous les tests existants passent sans changer leurs attentes : 212 tests unitaires, 48 d'intégration, dont S1 (4 / 4),
  S2 (13 / 13) et S3 (5 / 5 cas comptés).
- Moins de dépendances, c'est moins de code tiers à surveiller : 6 dépendances retirées.

**DevOps (mise à jour des dépendances, §4.4).**
- `spring-boot-starter-parent` 3.1.10 → **4.1.3** (Spring 7.0.11, Spring Security 7.1.3, Tomcat 11.0.27). Les versions
  forcées à la main (`starter-websocket` 3.2.4, plugin Maven 3.1.6) sont retirées : Spring Boot les gère toutes
  ensemble. `opencsv` 5.9 → 5.12.0.
- Adaptations suivant le guide de migration de Spring Boot 4 : starters renommés (`webmvc`, `security-oauth2-resource-server`,
  starters de test), propriétés MongoDB `spring.data.mongodb.*` → `spring.mongodb.*`, Spring Security 7
  (`DaoAuthenticationProvider` reçoit le service des utilisateurs dans son constructeur), Testcontainers 2 (nouveau
  paquet de `MongoDBContainer`), nouveau paquet de `@AutoConfigureMockMvc`.
- `SwaggerConfig` disparaît avec `springfox`. Son `@EnableWebMvc` passe dans `WebMvcConfig`, qui règle Jackson 3
  comme Jackson 2 (`JsonMapper.builderWithJackson2Defaults()`, dates en nombres et en tableaux).
- Le pipeline existant reconstruit et reteste l'API à chaque PR ; aucun job n'est modifié.

**Résultat.** Trivy 0.77.0, même commande qu'à v0 (`trivy fs --scanners vuln --offline-scan`), même base de
vulnérabilités du 15/12/2026 pour les deux versions (v0 rescannée ce jour-là : mêmes nombres qu'au 07/12).
CVSS ≥ 9 et date du correctif : `scripts/s4_cvss9.py`, comme à v0.

| Mesure (API) | v0 | Après l'action 3 | Cible |
|---|---|---|---|
| Constats Trivy (CVE distinctes) | 99 (94) | **0 (0)** | - |
| S4 : vulnérabilités CVSS ≥ 9 avec correctif depuis plus d'un mois | 18 | **0** | 0 |
| Format JSON des dates lu par le client | tableau / nombre | **tableau / nombre** (figé par un test) | inchangé |

Fichiers : `docs/improve/dependances/trivy-api-3a.json`, `trivy-api-v0-base-du-15-12.json`, `s4-cvss9-api-3a.csv`.

**Limites.**
- La documentation Swagger générée par `springfox` n'existe plus. La remplacer serait une nouvelle fonctionnalité,
  hors du périmètre de l'action.
- Le résultat dépend de la base de vulnérabilités du jour : une CVE publiée demain peut changer le nombre. C'est le
  rôle du contrôle automatique de l'action 17.
- `jjwt-jackson` 0.11.5 utilise encore Jackson 2, dont Spring Boot 4 gère la version (2.21.8).

## Action 3 (partie client) : les dépendances du client et les délais de correction (S4)

**Défaut.** À v0, `npm audit` trouvait 5 alertes de score CVSS ≥ 9 dans le client, dont 4 avec un correctif sorti depuis
plus d'un mois. Les 5 paquets touchés (`immutable`, `cipher-base`, `proxy-addr`, `sha.js`, `websocket-driver`) sont des
dépendances **indirectes**, toutes amenées par les outils de build et le serveur de développement. Surtout, le projet
n'avait **aucun** délai de correction écrit : les 360 vulnérabilités trouvées (99 dans l'API, 261 dans le client)
restaient sans échéance, et rien ne permettait de dire si l'une d'elles était en retard.

**DevOps (mise à jour des dépendances, §4.4).**
- `npm update` de 4 paquets, dans les plages de versions déjà permises par leurs parents : `immutable` 4.3.5 → 4.3.9,
  `cipher-base` 1.0.4 → 1.0.7, `proxy-addr` 2.0.7 → 2.0.8, `sha.js` 2.4.11 → 2.4.12. Seul `package-lock.json` change.
- `websocket-driver` 0.7.4 → 0.8.3 : son parent `sockjs` (serveur de développement d'Angular) le bloque en `^0.7.4`.
  Un `overrides` dans `package.json` force la version corrigée, sans toucher à `sockjs`.
- **Aucune mise à jour majeure d'Angular** : le plan d'action l'exclut, elle changerait tout le client.
- Vérifié : `npm ci --legacy-peer-deps` et `ng build --configuration development` passent ; le pipeline refait les deux
  à chaque PR.

**Qualité (Sécurité, Résistance : contrat S4, ASVS 15.1.1 et 15.2.1).**
- **Délais écrits et versionnés** dans `qualite/delais-correction.json`, selon le score CVSS v3 :

  | Score CVSS | Délai | Source |
  |---|---|---|
  | ≥ 9,0 (critique) | 1 mois | PCI DSS 6.3.3 |
  | 7,0 à 8,9 (haute) | 3 mois | décision d'équipe (ASVS 15.1.1 : délai selon le risque) |
  | 4,0 à 6,9 (moyenne) | 6 mois | décision d'équipe |
  | < 4,0 ou sans score | 12 mois | décision d'équipe |

  Le délai compte à partir de la première détection. Le changer demande une PR relue, comme un seuil du contrat.
- **Registre calculé, pas écrit à la main** : `scripts/s4_registre.py` lit les rapports Trivy et `npm audit`, applique
  ces délais et écrit `docs/mesures/v1/securite/registre-vulnerabilites.csv` : identifiant, paquet, version, score,
  délai, échéance, échéance dépassée ou non, et raison pour laquelle la vulnérabilité reste (outil de développement non
  livré, correctif seulement par une mise à jour majeure, correctif compatible à appliquer, aucun correctif publié).
- Le script s'arrête en erreur (code 1) si une vulnérabilité n'a pas de délai. Il garde la date de première détection
  d'une vulnérabilité déjà connue : une échéance ne recule pas en relançant la mesure (vérifié : relancé au 01/04/2027,
  les 89 vulnérabilités hautes passent en « dépassée »).
- Même comptage qu'à v0 : vulnérabilités uniques, des deux côtés.

**Résultat.** Mesuré le 15/12/2026 : `npm audit --json --package-lock-only` (npm 10.8.2), Trivy 0.77.0 (base du
15/12/2026, même commande qu'à v0), `scripts/s4_cvss9.py` et `scripts/s4_registre.py`.

| Mesure | v0 | Avant l'action (base du jour) | Après l'action | Cible |
|---|---|---|---|---|
| Alertes CVSS ≥ 9 du client (dont correctif depuis plus d'un mois) | 5 (4) | 5 (4) | **0 (0)** | 0 |
| S4 total, API + client : CVSS ≥ 9 avec correctif depuis plus d'un mois | 22 | 4 | **0** | 0 |
| Vulnérabilités du client (alertes uniques) | 261 | 264 | **248** | - |
| Vulnérabilités sans délai de correction écrit (API + client) | 360 | 264 | **0** (248 avec délai) | 0 |
| Vulnérabilités dont l'échéance est dépassée | - | - | **0** | 0 |

Les 248 restantes, par délai : 89 à 3 mois, 77 à 6 mois, 82 à 12 mois. 197 sont dans des outils de développement,
non livrés ; 163 ont un correctif compatible, 83 ne se corrigent qu'avec une mise à jour majeure (surtout Angular),
2 n'ont aucun correctif publié.

Fichiers : `docs/mesures/v1/securite/` (`npm-audit-v1.json`, `trivy-api-v1.json`, `s4-cvss9-v1.csv`,
`registre-vulnerabilites.csv`).

**Limites.**
- Pour le client, l'identifiant est celui de l'alerte GitHub (GHSA) donné par `npm audit`, qui ne donne pas la CVE.
  La page de chaque alerte GHSA indique sa CVE.
- Seuls les délais critiques (1 mois) viennent d'une norme. Les trois autres sont une décision d'équipe.
- 89 vulnérabilités hautes arrivent à échéance le 15/03/2027 : il faudra les corriger avant, souvent par la mise à jour
  majeure d'Angular, exclue de cette action.
- Le registre est à recalculer à chaque nouvelle mesure ; le rendre bloquant dans le pipeline relève de l'action 17.

## Action 17 : les contrôles de sécurité bloquants dans le pipeline (S3 et S4)

**Défaut.** À v0, S3 (secrets écrits en dur) et S4 (dépendances vulnérables) n'étaient mesurés qu'à la main, avec
Gitleaks, Trivy et `npm audit` lancés par `scripts/analyse-wassim.sh`. Le pipeline ne lançait aucun de ces outils : un
nouveau secret ou une dépendance critique pouvait arriver dans `develop` sans que personne ne le voie, et une nouvelle
CVE publiée sur une dépendance déjà présente n'était vue qu'à la mesure suivante.

**DevOps (DevSecOps dans le pipeline, §4.4).**
- Nouveau workflow réutilisable `.github/workflows/securite.yml`, appelé par `ci.yml` (job « Sécurité ») à chaque PR et
  à chaque push sur `develop` et `main`. Le job « Publication : artefact de build » l'attend : sans contrôles verts,
  pas d'artefact.
- Il tourne aussi **chaque lundi** sur `develop`, et à la main (« Run workflow ») : une nouvelle CVE arrive sans commit.
- Job **Secrets (Gitleaks 8.30.1)** : fichiers actuels (`gitleaks dir`) **et** commits depuis `v0-baseline`
  (`gitleaks git --log-opts="v0-baseline..HEAD"`), avec `.gitleaks.toml` (règles par défaut + règle
  `code-acces-en-dur`). Un secret retiré dans un commit suivant reste donc visible dans l'historique de la PR.
- Job **Dépendances (Trivy 0.77.0, npm audit)** : mêmes commandes qu'à la mesure v0 (compilation de l'API puis
  `trivy fs --offline-scan` ; `npm audit --json --package-lock-only`), sur la base de vulnérabilités du jour.
- Mêmes versions d'outils qu'aux mesures v0 et v1. Gitleaks et Trivy sont téléchargés depuis leur page de version
  GitHub et leur empreinte SHA-256 est vérifiée avant usage.
- Rapports JSON et CSV en artefacts (`securite-gitleaks`, `securite-dependances`) et tableaux dans le résumé du run.

**Qualité (Sécurité, Authenticité S3 et Résistance S4 : seuils du contrat appliqués en continu).**
- Le pipeline est rouge exactement quand un seuil du contrat est franchi, pas au-delà :
  - S3 : au moins 1 secret trouvé par Gitleaks (seuil 0) ;
  - S4 : au moins 1 vulnérabilité CVSS ≥ 9 dont le correctif public existe depuis plus d'un mois
    (`scripts/s4_cvss9.py --bloquant`, même règle qu'à v0). Une CVE publiée le jour même et sans correctif ne bloque
    donc pas toute l'équipe : elle entre dans le registre avec son délai ;
  - S4 : une vulnérabilité sans délai écrit, ou dont l'échéance est dépassée (`scripts/s4_registre.py --bloquant`,
    délais de `qualite/delais-correction.json`, OWASP ASVS 15.2.1). Les dates de première détection viennent du
    registre du dépôt, `docs/mesures/v1/securite/registre-vulnerabilites.csv`.
- **Pas de faux vert** : si une date de correctif ne peut pas être lue (réseau, limite d'appels), `s4_cvss9.py --bloquant`
  s'arrête en erreur (code 2) au lieu de compter la vulnérabilité comme « non comptée ». De même, un rapport
  `npm audit` sans liste de vulnérabilités (registre injoignable) fait échouer le job.
- Sans `--bloquant`, les deux scripts gardent leur comportement de mesure : la mesure v0 rejouée donne le même CSV
  (`s4_cvss9.py --comparer docs/mesures/v0/securite/s4-cvss9-v0.csv` : code 0).

**Résultat.** Vérifié le 17/12/2026 avec les mêmes outils que le pipeline.

| Contrôle | v0 | Branche de l'action | Secret ajouté exprès (essai local) |
|---|---|---|---|
| Gitleaks, fichiers actuels | 1 secret | **0** | 1 (`"demo1234".equals(...getCode())`) |
| Gitleaks, commits depuis `v0-baseline` | - | **0** (110 commits) | 1 |
| S4 : CVSS ≥ 9 avec correctif depuis plus d'un mois (`--bloquant`) | 22 au 07/12 ; 4 bloquantes au 17/12 (client), code 1 | **0**, code 0 | - |
| S4 : vulnérabilités sans délai / échéance dépassée | 360 / - | **0 / 0** (248 avec délai) | - |
| Contrôles de sécurité dans le pipeline | aucun | **2 jobs bloquants** | - |

- Essai local avec Gitleaks 8.30.1 et les mêmes commandes que le job « Secrets », sur une copie du code où
  `"demo1234".equals(signupRequest.getCode())` est ajouté dans `AuthServiceImpl.java` : 1 secret trouvé par la règle
  `code-acces-en-dur`, dans les fichiers comme dans le commit, code de sortie 1 (le job serait rouge).
- Registre recalculé au 16/03/2027 (essai) : les 2 premières échéances hautes du 15/03/2027 font échouer le contrôle,
  comme prévu.

**Limites.**
- Les nouvelles vulnérabilités trouvées par le pipeline reçoivent la date du jour comme première détection, mais le
  pipeline n'écrit pas dans le dépôt : leur échéance ne court vraiment qu'une fois le registre recalculé et versionné
  (mesure v1, ou mise à jour du registre par PR).
- Le contrôle S4 dépend de services en ligne (base Trivy, registre npm, Maven Central, alertes GitHub). En cas de
  panne, il échoue au lieu de passer.
- Le lancement du lundi teste `develop` seulement ; `main` est contrôlé à chaque fusion.
- Les 2 jobs sont **obligatoires** depuis le 26/12/2026 : règles `protect-develop` et `protect-main` du dépôt GitHub,
  10 contrôles exigés au lieu de 8 (capture `17-4`).

## Action 29 : l'endpoint de santé et le smoke test (supervision)

**Défaut.** À v0, l'API n'a aucun moyen de dire si elle fonctionne : pas d'Actuator dans `api/pom.xml` (0 occurrence),
pas de route `/health`, aucun test après une mise en service (audit DevOps, ligne « Supervision »). Si MongoDB tombe,
l'API reste lancée mais chaque page renvoie une erreur : la panne est découverte par l'utilisateur.

**DevOps (supervision et vérification après déploiement, §4.5).**
- `spring-boot-starter-actuator` ajouté à l'API. Un seul endpoint est exposé, `GET /actuator/health`
  (`management.endpoints.web.exposure.include=health`) ; JMX est coupé. L'état global agrège les indicateurs de
  Spring Boot, dont **MongoDB** : base injoignable = `DOWN` et HTTP 503.
- `WebSecurityConfiguration` : `GET /actuator/health` est ouvert sans jeton (un outil de supervision n'a pas de
  compte). Ce chemin exact seulement : `/actuator`, `/actuator/env`, `/actuator/health/mongo`… restent fermés (403).
- Nouveau `scripts/smoke-test.sh [url_api] [url_client]` : attend que l'API écoute (180 s au plus, `SMOKE_DELAI`),
  puis 4 contrôles, et s'arrête au premier échec avec le code 1 :
  1. santé `200` et `"status":"UP"` (MongoDB comprise) ;
  2. route publique `GET /api/visitors/packs` = 200 (l'API lit vraiment la base) ;
  3. route protégée sans jeton `GET /api/clients/{email}` = 403 (la sécurité est active) ;
  4. page du client = 200 avec `<app-root>` (le client est servi).
- Chaque requête a une durée maximale (10 s, 40 s pour la santé car le pilote MongoDB attend 30 s avant de répondre
  `DOWN`) : une API bloquée fait échouer le test au lieu de le faire attendre. Le script est celui que le déploiement
  continu (action 16) lancera après chaque mise en service.

**Qualité (Fiabilité, disponibilité ; Sécurité, confidentialité).**
- La disponibilité devient vérifiable par une machine : un seul appel dit si l'application peut servir, base comprise.
- Le smoke test vérifie un parcours minimal de bout en bout, pas seulement que le processus tourne : une API lancée
  mais sans base est rouge.
- Rien n'est publié en plus : `show-details=never` et `show-components=never`, la réponse est réduite à l'état
  (`UP` ou `DOWN`), sans version, ni nom de base, ni variable d'environnement. Les autres endpoints d'Actuator ne
  sont pas exposés, même avec un jeton administrateur (404).
- Nouveau test d'intégration `SanteIT` (5 tests, vraie base MongoDB en conteneur), rejoué à chaque PR :
  santé `UP` sans jeton et sans détail ; `UP` aussi avec un jeton invalide ; l'indicateur MongoDB fait partie de la
  santé ; `/actuator`, `/actuator/env`, `/actuator/beans`, `/actuator/health/mongo` = 403 sans jeton ;
  `/actuator/env`, `/actuator/beans`, `/actuator/configprops` = 404 avec un jeton administrateur.

**Résultat.** Vérifié le 18/12/2026 sur le poste de développement (API de la branche, MongoDB 6.0 en conteneur,
client dans son image nginx).

| Contrôle | v0 | Branche de l'action |
|---|---|---|
| Endpoint de santé | aucun (0 Actuator) | `GET /actuator/health` = 200 `UP` |
| `SanteIT` | - | 5 / 5 ; sans la règle `permitAll` : 2 échecs (santé refusée, 403) |
| Smoke test, application complète | aucun | 4 / 4 contrôles, code 0 |
| Smoke test, MongoDB arrêtée | - | santé HTTP 503 `DOWN`, code 1 en 32 s |
| Smoke test, API absente (`SMOKE_DELAI=6`) | - | « l'API n'écoute pas », code 1 |
| Smoke test, MongoDB relancée | - | 4 / 4, code 0 |

**Limites.**
- Le smoke test n'est lancé par le pipeline qu'avec le déploiement continu (action 16) : c'est là que le pipeline
  échoue si l'application déployée ne répond pas. Dans cette action, il se lance à la main.
- La santé dit si l'application répond maintenant ; elle ne mesure ni les temps de réponse ni l'historique des pannes.
- Sans base, la réponse `DOWN` arrive après 30 s (délai du pilote MongoDB), pas immédiatement.

## Action 16 : le déploiement continu vers le staging (DORA)

**Défaut.** À v0, aucune livraison n'est automatisée (hypothèse H7 confirmée) : pas d'image versionnée, pas de registre,
pas d'environnement de staging, pas de script de déploiement. DORA v0 (estimé, `docs/mesures/v0/dora.md`) : environ
**1 mise en service par mois**, à la main, **délai médian ≈ 2 semaines** entre une modification et sa mise en service,
25 % des mises en service avec une erreur découverte pendant la démonstration.

**DevOps (livraison continue, environnement de staging, §4.5).**
- `scripts/construire-images.sh <version>` : construit l'image de l'API et celle du client avec les Dockerfiles
  multi-étapes de l'environnement de mesure (`docker/v0/{api,web}`), en leur donnant le code courant du dépôt. Chaque
  image a 2 étiquettes : la version `1.0.<n° d'exécution du pipeline>` et le commit court ; les étiquettes OCI
  `source`, `revision` et `version` relient l'image au dépôt et au commit.
- `compose.staging.yaml` : API + client + MongoDB 6.0 (volume `mongo-staging`, gardé d'un déploiement à l'autre).
  Rien n'y est construit : les images viennent du registre, par version. Secrets par l'environnement ou `.env`
  uniquement (`JWT_SECRET` obligatoire). Projet compose distinct de l'environnement de mesure v0.
- `scripts/deploy.sh <version>` : vérifie la version, Docker, les variables obligatoires et les ports 8080 et 4200 ;
  télécharge les images ; démarre ; lance le smoke test de l'action 29. Si le smoke test échoue : état des conteneurs,
  100 dernières lignes de journal, commande de retour arrière, code 1. **Retour arrière = la même commande avec la
  dernière version réussie**, notée sur la machine à chaque succès (`.staging-version`, non versionné).
- `.github/workflows/cd.yml`, appelé par `ci.yml` (job « Déploiement continu ») à chaque push sur `main`, **seulement
  après** les 5 stages et les contrôles de sécurité :
  1. « Images » : construction, étiquettes, publication sur **GHCR** (`ghcr.io/wassimouertani/domiaffaire-api` et
     `domiaffaire-web`) avec le jeton du pipeline, sans secret ajouté ;
  2. « Déploiement » : `scripts/deploy.sh <version>` dans l'environnement GitHub **`staging`**, qui enregistre chaque
     déploiement (date, commit, succès ou échec). Un seul déploiement à la fois, jamais annulé en cours.
- Sur une PR qui modifie le déploiement (Dockerfiles, compose, scripts, `cd.yml`) : job « Essai du déploiement »,
  mêmes images et même script, **sans publication ni environnement** : le déploiement est testé avant la fusion.
- `ci.yml` : un nouveau push n'annule plus le pipeline en cours sur `main` (il pourrait arrêter un déploiement à
  mi-chemin) ; sur les autres branches, l'annulation reste.
- Choix du staging : le pipeline déploie et teste sur le runner GitHub ; le poste de l'équipe lance le même
  `scripts/deploy.sh` avec la même image publiée, pour les sessions de qualité en usage (action 25). Pas de runner
  auto-hébergé : sur un dépôt public, il pourrait exécuter le code d'une PR inconnue sur ce poste.
- `scripts/smoke-test.sh` corrigé : derrière un port publié par Docker, la connexion est acceptée avant que l'API
  écoute (curl 52 ou 56, et non 7 « connexion refusée ») ; le test attend aussi dans ces deux cas.

**Qualité (Fiabilité, disponibilité et récupération ; métriques de processus DORA).**
- Ce qui est déployé est exactement ce qui a été testé : l'image publiée est construite dans le même pipeline, après
  les tests, la couverture, le Quality Gate et les contrôles de sécurité, et l'étiquette commit permet de retrouver le
  code exact d'une version.
- Une version qui ne répond pas est détectée tout de suite (smoke test) et non pendant une démonstration : c'est la
  cause du taux d'échec v0 (25 %).
- Le retour arrière est une commande connue, affichée à chaque échec : il agit sur le temps de rétablissement.
- Les 4 métriques DORA v1 se calculent sur des traces (déploiements de l'environnement `staging`, historique Git) et
  non plus sur un témoignage, avec les définitions de `docs/mesures/v0/dora.md` (section 5). Valeurs v1 : clôture.

**Résultat.** Sur le poste de développement le 18/12/2026, images construites par
`scripts/construire-images.sh`, `DEPLOY_PULL=non` (avant la première version publiée) :

| Contrôle | v0 | Branche de l'action |
|---|---|---|
| Image versionnée, registre, staging, script de déploiement | aucun | 2 images étiquetées (version + commit), GHCR, `compose.staging.yaml`, `scripts/deploy.sh` |
| Premier déploiement (`1.0.0-local`) | à la main | smoke test 4 / 4, code 0, 23 s (API joignable après 7 s) |
| Nouvelle version (`1.0.1-local`) | - | 4 / 4, code 0, ancienne version affichée pour le retour arrière |
| Version cassée exprès (image du client à la place de celle de l'API ; attente limitée à 20 s) | - | « l'API n'écoute pas après 20 s », état et journaux affichés, retour arrière proposé, code 1 |
| Retour arrière (`deploy.sh 1.0.0-local`) | - | 4 / 4, code 0 |
| Version absente du registre / `JWT_SECRET` absent | - | arrêt avant tout démarrage, code 1 |
| Déploiement à chaque fusion sur `main` | ≈ 1 / mois, à la main | automatique, après les 5 stages et la sécurité |

Pipeline (GitHub Actions) et poste, après la première livraison `develop` → `main` (PR #69, 26/12/2026) :

| Contrôle | Résultat |
|---|---|
| Essai du déploiement sur la PR de l'action (job « Essai », sans publication) | vert, 4 min 26 s (images construites, déployées, smoke test 4 / 4) |
| Pipeline `ci` n° 120 sur `main` (commit `4617fab`) | succès, 11 min 38 s ; « Images » 4 min 6 s, « Déploiement » 42 s |
| Images publiées sur GHCR | `domiaffaire-api` et `domiaffaire-web`, étiquettes `1.0.120` et `4617fab`, paquets publics |
| Environnement GitHub `staging` | 1 déploiement enregistré (26/12/2026, commit `4617fab`) |
| Même version sur le poste (`bash scripts/deploy.sh 1.0.120`, images téléchargées depuis GHCR) | smoke test 4 / 4, code 0 (API joignable après 8 s) |

**Limites.**
- Le staging du pipeline vit le temps du job : il prouve que la version démarre et répond, il ne reste pas en ligne.
  Le staging durable est le poste de l'équipe, mis à jour par la même commande.
- Le client appelle l'API sur `http://localhost:8080` (adresse écrite dans son code) : le staging doit tourner sur la
  machine du navigateur, ports 8080 et 4200. Une seule de ces deux applications à la fois : v0 (`compose.yaml`) ou
  staging.
- La version `1.0.120` a été construite avec le client en configuration « development » : le build de production n'était pas
  encore corrigé (action 8). Depuis les actions 8 et 15, l'image est construite en production.
- Les paquets GHCR d'un compte personnel sont privés à leur création : ils ont été rendus publics à la main
  (réglage du paquet), une seule fois.

## Action 25 : les sessions de qualité en usage (U1, U2, U3)

**Défaut.** Au questionnaire de v0, U1 = 91 % (32 / 35), mais U2 (temps de C2) et U3 (SUS) n'ont aucune valeur : le
temps et le SUS standard n'étaient pas dans le formulaire. Cause : pas d'environnement stable pour des sessions
comparables (H7). Le protocole et le calcul viennent de `docs/improve/partie-ines.md` ; cette partie prépare et mène
les sessions.

**DevOps (environnements comparables, décrits en code).**
- v0 : `docker compose --env-file .env --env-file infra/env/v0.env up --build -d` (code du tag `v0-baseline` ;
  depuis l'action 15, `docker compose up` seul lance la version actuelle). v1 : la version publiée par le pipeline, déployée par
  `scripts/deploy.sh <version>` (action 16).
- `scripts/donnees-demo.sh v0|staging` met les mêmes données de départ sur les deux : 1 administrateur, 3 packs,
  4 questions fréquentes. Une base neuve n'a aucun pack, donc aucune demande de domiciliation n'est possible. Le script
  peut être relancé sans créer de doublon, et sort en code 1 si le contenu n'est pas exactement celui des sessions.
- Mot de passe de l'administrateur lu dans l'environnement (`ADMIN_PASSWORD`), jamais dans le dépôt.

**Qualité (Utilisabilité : efficacité, efficience, satisfaction).**
- Un seul scénario pour tous (`fiche-participant.md`) : société en cours de création, 3 documents fictifs, pack
  Business. Le formulaire demande de 2 à 6 documents selon la forme juridique : sans ce choix fixe, U2 comparerait des
  demandes différentes.
- `fiche-observateur.md` : quand une tâche est réussie, ce qui compte comme une aide, début et fin du chronomètre.
- SUS standard de Brooke, dans sa version française validée (Gronier et Baudet, 2021).

**Contrôle avant les sessions** (26/12/2026, copies isolées de v0 et de la version `1.0.120`) :

| Contrôle | v0 | v1 (`1.0.120`) |
|---|---|---|
| Données de départ : création, relance, remise à zéro | code 0 | code 0 |
| Mauvais mot de passe, ou pack en trop | code 1 | code 1 |
| Scénario C1, C2, C3 rejoué par un navigateur automatique | demande envoyée, état `IN_PROGRESS` affiché | demande envoyée, état `IN_PROGRESS` affiché |
| Durée d'affichage du message de confirmation (fin du chronomètre) | environ 5 s | environ 5 s |

**Résultat.** Le 26/12/2026, 11 réponses ont été reçues par le formulaire : 6 pour v0 et 5 pour v1. Données anonymisées :
`docs/improve/qualite-usage/resultats-v0.csv` et `resultats-v1.csv`. Calcul :
`python scripts/qualite_usage.py docs/improve/qualite-usage/resultats-v0.csv docs/improve/qualite-usage/resultats-v1.csv`

| Mesure | v0 (6 réponses) | v1 (5 réponses) | Cible | Atteinte ? |
|---|---|---|---|---|
| U1, tâches réussies sans aide | 94,4 % (17 / 18) | 93,3 % (14 / 15) | ≥ 78 % | oui |
| U2, temps de C2 (moyenne géométrique) | 138 s (4 temps) | 163 s (3 temps) | pas de hausse significative | oui (p = 0,40), à confirmer |
| U3, score SUS moyen | 53,3 | 64,0 | ≥ 68, sans baisse significative | **non** (pas de baisse : p = 0,92) |

**Interprétation.** Presque toutes les tâches sont réussies sans aide ; les 2 aides concernent C2, le dépôt de la demande. Le
SUS est plus haut à v1 mais reste sous 68 : la cible U3 n'est pas atteinte. Il faudrait simplifier le formulaire de
domiciliation. Avec si peu de réponses, l'écart entre v0 et v1 peut venir du hasard : on ne conclut pas à une amélioration.

**Limites des données.**
- 2 temps écartés des fichiers : 4 s (P01, v0), impossible pour ce formulaire, et 3 s (P08, v1), tâche faite avec aide.
  2 autres temps n'ont pas été saisis (P03, P11). U2 repose sur 7 temps, dont un de 30 s (P05), douteux ; sans lui, p = 0,75.
- P04 (v0) et P07 (v1) sont identiques (temps, notes et remarque). Sans cette paire, U1 v1 vaut 91,7 % et le SUS v1 65,0 :
  les conclusions ne changent pas.
- P01 (v0) et P10 (v1) ont le même prénom, alors que le protocole demande des personnes différentes.
- Les réponses ont été envoyées à quelques minutes d'intervalle et il n'y a pas de fiche d'observateur : le déroulement des
  sessions ne peut pas être vérifié.

## Action 30 : le README du projet

**Défaut.** À v0, la seule documentation est le README par défaut d'Angular CLI (`docs/audit-devops.md`) : un nouveau
membre ne peut pas démarrer seul. Cause : un seul développeur, aucune documentation (H1).

**DevOps (mise en route reproductible).**
- `README.md` à la racine : but, technologies, prérequis, démarrage en 3 étapes, développement local, tests, Docker
  Compose, pipeline, déploiement et retour arrière, règles de branches, pannes fréquentes.
- Il dit ce que lance chaque fichier Compose : `compose.yaml` = version actuelle (v0 avec
  `infra/env/v0.env`), `compose.staging.yaml` par `scripts/deploy.sh` = version publiée.

**Qualité (Maintenabilité durable, §5.4).**
- Les seuils bloquants du Quality Gate et les contrôles de sécurité sont expliqués, avec un lien vers le fichier
  versionné qui fait foi : un membre comprend pourquoi sa PR est refusée.
- Les règles de contribution (tests dans la même PR, relecture, seuils) gardent la qualité après le projet.

**Résultat** (26/12/2026, clone neuf de `develop` avec le nouveau README) :

| Contrôle | Résultat |
|---|---|
| Étape 1 (`.env`, clé tirée au hasard) | configuration de `compose.staging.yaml` acceptée avec `.env` seul |
| `./mvnw verify` | 215 tests unitaires et 53 d'intégration, 0 échec, 1 min |
| `./mvnw spring-boot:run` | santé `UP` (ports changés pour l'essai) |
| `npm ci --legacy-peer-deps`, puis `npm start` | client servi (port changé pour l'essai) |
| Liens et ancres du README | 0 lien cassé vers un fichier du dépôt |

**Limite.** Ces commandes ont été rejouées sur le poste de développement, où les outils sont déjà installés. L'essai
par un autre membre, sur son poste et avec le README seul, reste à faire.

## Preuves

Captures dans `docs/improve/captures/wassim/` :

| Capture | Ce qu'elle montre | Source |
|---|---|---|
| `09-1-v0-gitleaks-1-secret.png` | v0 : 1 secret, règle `code-acces-en-dur`, `AuthServiceImpl.java:46` | Gitleaks 8.30.1 sur `v0-baseline` |
| `09-2-gitleaks-0-secret.png` | code actuel : 0 secret, même outil et mêmes règles | Gitleaks 8.30.1 sur les fichiers du dépôt |
| `09-3-inscription-abcd-refusee.png` | inscription comptable avec `abcd` : HTTP 400 | requête de `s3_tests_v0.py` sur l'API corrigée |
| `09-4-tests-code-comptable.png` | 11 tests, 0 échec | `mvnw test -Dtest=AuthServiceImplTest` |
| `13-pr-relue-commentee.png` | PR #49 fusionnée : relue, commentée et approuvée par un autre membre | GitHub, PR #49 |
| `28-1-v0-exception-jwt.png` | v0 : les 3 jetons refusés par une exception non gérée | journal de l'API v0 pendant `s3_tests_v0.py` |
| `28-2-s3-rouge-filtre-casse.png` | contrôle de la date d'expiration retiré exprès : test rouge | `mvnw verify -Dit.test=S3AuthenticiteIT` |
| `28-3-s3-resultats.png` | les 5 cas comptés refusés, les contrôles conformes | `api/target/mesures/s3.csv` |
| `28-4-s3-vert-pipeline.png` | `S3AuthenticiteIT` vert dans le pipeline | GitHub Actions, job des tests d'intégration |
| `10-1-v0-xss-alerte.png` | client v0 : l'alerte « XSS » s'ouvre sur les détails de la demande piégée | client v0, page « Consultations », après `deposer_consultation_xss.py` |
| `10-2-xss-bloque.png` | client corrigé, même demande : pas d'alerte, texte en gras et en italique affiché | client de `feature/10-xss`, même API, même compte |
| `03-1-verify-vert.png` | Spring Boot 4.1.3 : 48 tests d'intégration (dont S1, S2, S3 et `FormatJsonDatesIT`), 0 échec, BUILD SUCCESS | `mvnw clean verify` |
| `03-2-dates-rouge-jackson3.png` | sans `WebMvcConfig` : `FormatJsonDatesIT` rouge, dates écrites en texte | `mvnw verify -Dit.test=FormatJsonDatesIT` |
| `03-3-trivy-api-0.png` | API après l'action : 0 vulnérabilité | Trivy 0.77.0, `--format table` |
| `03-4-domiciliation-navigateur.png` | demande de domiciliation envoyée par le client web sur l'API en Spring Boot 4.1.3 | client web, navigateur |
| `03-5-s4-cvss9-0.png` | après la mise à jour du client : 0 vulnérabilité CVSS ≥ 9, API et client, total S4 = 0 | `scripts/s4_cvss9.py` sur les rapports v1 |
| `03-6-registre-0-sans-delai.png` | 248 vulnérabilités avec un délai écrit, 0 sans délai, 0 échéance dépassée | `scripts/s4_registre.py` |
| `03-7-client-dev-navigateur.png` | le client tourne avec les paquets mis à jour (serveur de développement, `websocket-driver` 0.8.3) | `npm start`, navigateur |
| `17-1-securite-vert.png` | « Sécurité / Secrets » et « Sécurité / Dépendances » verts, avec le résumé : 0 secret, total S4 = 0, 0 sans délai | GitHub Actions, run `ci` de la PR de l'action 17 |
| `17-3-s4-bloquant-v0.png` | rapports v0, mode bloquant : 4 vulnérabilités CVSS ≥ 9 listées « BLOQUANT », code de sortie 1 | `scripts/s4_cvss9.py --bloquant` |
| `17-4-controles-obligatoires.png` | règles de `develop` : les 2 contrôles de sécurité obligatoires en plus des 8 jobs `ci` | GitHub, Settings > Rules |
| `29-1-sante-it-vert.png` | `SanteIT` : 5 tests, 0 échec | `mvnw verify -Dit.test=SanteIT` |
| `29-2-smoke-vert.png` | application complète : 4 contrôles sur 4, code de sortie 0 | `bash scripts/smoke-test.sh` |
| `29-3-smoke-rouge-mongodb.png` | MongoDB arrêtée : santé HTTP 503 `DOWN`, code de sortie 1 | `bash scripts/smoke-test.sh` après `docker stop` |
| `16-1-deploiement-rouge-retour.png` | version cassée exprès : smoke test en échec, journaux, commande de retour arrière, code 1 | `bash scripts/deploy.sh 1.0.2-casse` sur le poste |
| `16-2-essai-pr-vert.png` | job « Essai du déploiement » vert sur la PR : images construites, déployées, smoke test 4 / 4 | GitHub Actions, run `cd` de la PR de l'action 16 |
| `16-3-pipeline-main-deploiement.png` | push sur `main` : 5 stages, sécurité, puis « Images » et « Déploiement » verts | GitHub Actions, run `ci` sur `main` |
| `16-4-environnement-staging.png` | déploiement enregistré dans l'environnement `staging` (date, commit) | GitHub, Deployments |
| `16-5-ghcr-paquets.png` | paquet public avec les étiquettes `1.0.<n>` et commit | GitHub, Packages |
| `16-6-deploy-poste-ghcr.png` | sur le poste : image téléchargée depuis GHCR, smoke test 4 / 4 | `bash scripts/deploy.sh 1.0.<n>` |
