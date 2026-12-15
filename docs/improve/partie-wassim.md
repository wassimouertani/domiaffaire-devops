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
