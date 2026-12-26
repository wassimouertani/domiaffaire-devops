# Phase Measure : partie de Firas Chabouh (M3, M4, famille web, défaut)

Cette page sert au chapitre Measure du rapport et au tableau `docs/mesures/v0/README.md`.
Version mesurée : tag `v0-baseline` (commit `84216f3`). Rien n'a changé dans le code de l'application.

Détails et fichiers bruts :

- M3 et M4 : `web/m3-m4-v0.md` (+ exports JSON dans `web/sonarqube/`, `web/eslint-v0.json`, `web/grep-any-v0.txt`)
- Famille web et build de production : `web/web-v0.md` (+ `web/lighthouse/`, `web/axe/`, `web/ng-build-v0.txt`)
- Défaut : `defauts/blog.md` (+ captures `web/captures/14-blog-liste-v0.png`, `15-blog-detail-inexistant-v0.png`)

Pour tout refaire : `bash scripts/analyse-firas.sh` (les sorties vont dans `analyse-sortie/firas/` ; le script les
compare avec ce dossier et écrit « identique » ou « DIFFÉRENT »).

## Lignes pour le tableau du README

| Métrique | Type | Valeur v0 | Outil | Commande | Ce que ça veut dire | Responsable |
|---|---|---|---|---|---|---|
| M3 `System.out` / `System.err` (S106) et `printStackTrace` (S4507) | Mesure du contrat ISO 25010 (Analysabilité) | **5 + 2 = 7** (seuil v1 : 0) | SonarQube 26.10.0.133078, profil DomiAffaire | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S106,java:S4507` | L'API écrit sur la sortie standard au lieu d'un logger : pas de niveau ni de contexte pour analyser une panne. Le `grep` du contrat (24) compte aussi 17 lignes en commentaire | Firas |
| M3 Appels `console.*` dans le client | Mesure du contrat ISO 25010 (Analysabilité) | **152** = 142 `console.log` + 10 `console.error` (seuil v1 : 0) | ESLint 8.57.1, règle `no-console` | `eslint --no-eslintrc -c outils/eslint-mesure/.eslintrc.json … "src/**/*.ts"` | `no-console` compte tous les appels à `console`, pas seulement `console.log`. Le `grep` du contrat (167) compte aussi 25 lignes en commentaire | Firas |
| M3 Méthodes de complexité cognitive > 15 (S3776) | Mesure du contrat ISO 25010 (Analysabilité) | API **1** (`DeadlineServiceImpl`, 18) ; client **1** (`auth.service.ts`, 17) (seuil v1 : 0) | SonarQube 26.10.0.133078 | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S3776` (et `typescript:S3776` sur `domiaffaire-web-v0`) | Peu de méthodes très imbriquées : la difficulté de lecture vient surtout de la taille des classes (M1) | Firas |
| M3 Méthodes de complexité cyclomatique > 20 (S1541) | Mesure du contrat ISO 25010 (Analysabilité) | API **0** ; client **0** (seuil v1 : 0) | SonarQube 26.10.0.133078 (S1541, seuil 20) | `api/issues/search?…&rules=java:S1541` (et `typescript:S1541`) | Seuil déjà atteint | Firas |
| M4 Ratio de dette technique | Mesure du contrat ISO 25010 (Modifiabilité) | API **2,9 %** (A) ; client **0,2 %** (A) (seuil v1 : < 5 %) | SonarQube 26.10.0.133078 | `api/measures/component?component=domiaffaire-api-v0&metricKeys=sqale_debt_ratio,sqale_rating,…` (et `domiaffaire-web-v0`) | Seuil atteint, mais le 0,2 % du client est tiré vers le bas par 37 013 lignes, dont de gros fichiers CSS copiés | Firas |
| M4 `any` dans le code TypeScript | Mesure du contrat ISO 25010 (Modifiabilité) | **405** dans tout le client (seuil v1 : 0 sur le code nouveau ou modifié) | typescript-eslint 5.62.0 (`no-explicit-any`) ; `grep` | `grep -rEo ':\s*any\b\|<any>\|as any\|any\[\]' --include=*.ts src \| wc -l` | Les deux outils donnent 405 : le compilateur ne contrôle pas les types à ces endroits | Firas |
| Web Lighthouse (5 pages) | Famille web | Performance : accueil **28**, inscription 69, domiciliation 72, blog 62, espace client 62 ; bonnes pratiques 73 sur les 3 pages client | Lighthouse 13.7.0, desktop, 1 passage, Chrome 158, `ng serve` | `node outils/lighthouse-mesure/lh-connecte.mjs docs/mesures/v0/web/lighthouse <pages>` | Accueil : CLS 0,495 et 670 ms de blocage ; pages client : erreurs JavaScript dans la console | Firas |
| Web axe (5 pages) | Famille web | 4 à 9 règles violées par page ; au moins 1 critique sur chaque page ; aucune page avec `<h1>` ni `<main>` | axe-core 4.14.1 (via `@axe-core/puppeteer`) | `node outils/lighthouse-mesure/axe-pages.mjs docs/mesures/v0/web/axe <pages>` | Images sans texte alternatif (4 pages), boutons sans nom (inscription) : un lecteur d'écran ne peut pas les décrire | Firas |
| Build de production Angular | Famille web | **échec** : 3 budgets de style dépassés (87,74 kB, 49,20 kB, 47,15 kB pour une limite de 4 kB) | Angular CLI 15.2.11 | `npx ng build --configuration production` | v0 ne peut pas être livrée en configuration de production ; `home` et `footer` contiennent la même feuille de style | Firas |
| Défaut « page blanche ou chargement sans fin sur le blog » | Défaut à reproduire | **Confirmé en partie** : page blanche oui, chargement sans fin non | v0 locale, Chrome 158 + puppeteer-core 26.0.0 | `node outils/lighthouse-mesure/observe-page.mjs /client/all-blogs …` (étapes dans `defauts/blog.md`) | Pas de message « aucun blog » ni de message d'erreur : une liste vide ou une erreur 404 donnent une page blanche | Firas |

## Texte pour le chapitre Measure

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, dans un dossier à part (`git worktree`). Je
n'ai rien changé dans le code. Pour M3 et M4, j'ai utilisé SonarQube 26.10 avec le profil d'équipe `DomiAffaire`,
créé et exporté avant les analyses, puis lu les résultats par l'API web de SonarQube. Pour le client, j'ai ajouté un
ESLint de mesure, hors du code de l'application (`outils/eslint-mesure/`), avec seulement les deux règles du
contrat (`no-console` et `no-explicit-any`) et la même version de TypeScript que le client (4.9.5). Pour la famille
web, j'ai mesuré 5 pages avec Lighthouse et axe. Le client garde la session dans `sessionStorage`, propre à chaque
onglet : j'ai donc écrit un petit script qui se connecte comme le client, puis mesure dans le même onglet. Les
réglages (desktop, 1 passage, cache chaud, `ng serve`) sont écrits pour être repris à l'identique en v1.

**Résultats.**

- M3 : 5 `System.out` et 2 `printStackTrace` dans l'API, 152 appels `console.*` dans le client (142 `console.log`
  et 10 `console.error`), 1 méthode de complexité cognitive > 15 de chaque côté, 0 méthode de complexité cyclomatique
  > 20.
- M4 : ratio de dette 2,9 % pour l'API et 0,2 % pour le client (note A), 405 `any` dans le client.
- Web : l'accueil a la plus mauvaise performance (28, la mise en page bouge beaucoup pendant le chargement) ; chaque
  page a au moins une violation d'accessibilité critique et aucune n'a de `<h1>` ni de `<main>`.
- Build de production : il échoue, car 3 fichiers CSS de composant dépassent 4 kB (jusqu'à 87,74 kB).
- Défaut : confirmé en partie. La page du blog est blanche quand il n'y a aucun article ou quand l'API répond 404,
  car le code n'affiche ni liste vide ni message d'erreur. Le chargement sans fin n'est pas reproduit.

**Limites.**

- Le contrat donne 24 (S106 + S1148) et 167 (`console.log`) : ces nombres viennent d'un `grep` qui compte aussi les
  lignes en commentaire. Les outils ne comptent que le code actif (7 et 142). Et 152 n'est pas un nombre de
  `console.log` : la règle `no-console` compte tous les appels à `console`.
- La règle S1148 n'existe pas dans SonarQube 26.10 : `printStackTrace()` est signalé par java:S4507.
- La note A du client ne veut pas dire que le client est facile à modifier : son nombre de lignes est gonflé par des
  fichiers CSS copiés, et 405 `any` échappent au contrôle des types.
- Le seuil `any` porte sur le code nouveau ou modifié : à v0, 405 est le point de départ, sur tout le client.
- Lighthouse : 1 seul passage par page, cache chaud, `ng serve` (le build de production échoue) ; les scores peuvent
  varier de quelques points d'un passage à l'autre.
- Le script de reproduction compare SonarQube, ESLint, le `grep` et les règles axe ; il affiche les scores
  Lighthouse sans les comparer.
- Sans compte admin, la base ne contient aucun blog : le défaut n'a pas été observé avec des articles.
- L'image `sonarsource/sonar-scanner-cli` a un script de démarrage qui échoue (`exec format error`) : il faut
  `--entrypoint sonar-scanner -w /usr/src`.
