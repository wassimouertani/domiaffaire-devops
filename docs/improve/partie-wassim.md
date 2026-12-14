# Phase Improve : partie de Wassim Ouertani (actions 3, 9, 10, 16, 17, 28, 29, 30 et sessions de l'action 25)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`) et part d'un défaut mesuré en phase 2. Pour chaque action : le défaut, ce qui a été
fait côté DevOps et côté Qualité, et la preuve dans le dépôt. Une action = une branche `feature/*` = une PR vers
`develop`, relue et commentée par un autre membre.

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche |
|---|---|---|---|---|
| 9 Secret en dur | S3 : 1 secret (Gitleaks) | Compromis gardé faute de temps (H8) | 0 secret | `feature/9-code-comptable` |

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

## Preuves

Captures dans `docs/improve/captures/wassim/` :

| Capture | Ce qu'elle montre | Source |
|---|---|---|
| `09-1-v0-gitleaks-1-secret.png` | v0 : 1 secret, règle `code-acces-en-dur`, `AuthServiceImpl.java:46` | Gitleaks 8.30.1 sur `v0-baseline` |
| `09-2-gitleaks-0-secret.png` | code actuel : 0 secret, même outil et mêmes règles | Gitleaks 8.30.1 sur les fichiers du dépôt |
| `09-3-inscription-abcd-refusee.png` | inscription comptable avec `abcd` : HTTP 400 | requête de `s3_tests_v0.py` sur l'API corrigée |
| `09-4-tests-code-comptable.png` | 11 tests, 0 échec | `mvnw test -Dtest=AuthServiceImplTest` |
