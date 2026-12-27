# Phase Control : partie de Firas Chabouh (actions 2, 4, 5, 8, 15, 23, 26)

La phase Control vérifie que l'amélioration tient : des verrous empêchent le retour en arrière, puis les mesures v0 sont
refaites avec les mêmes outils. Cette partie couvre M3 (Analysabilité), M4 (Modifiabilité), le build de production et la
famille web (Lighthouse, axe).

**Commit mesuré : `26b4405dbf4372d689c5577ee399433afb091511` (`develop` après la PR #85, `fix/8-marge-packs`, petite
correction CSS de l'action 8)**, avant le tag `v1-final`, comme pour Ines et Wassim. Toutes les actions de Firas qui changent le code de
l'application sont dans ce commit. L'action 26 (Infrastructure as Code, PR #82) ne change pas le code de
l'application : elle n'entre pas dans cette mesure.
Les scripts ont été essayés sur `fa60327` : ces essais servent à vérifier les scripts, leurs chiffres ne sont pas
retenus. **Mesure retenue :** M3, M4, ESLint et build par le run
[52012303866](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52012303866) du workflow
`mesure-v1-firas` (PR #87, « officielle : avant-tag » sur `26b4405`, 26/12/2026) ; Lighthouse et axe sur le poste le
même jour, sur le même commit. Fichiers bruts : `docs/mesures/v1/web/` (tableau calculé : `resume-firas-v1.md`).
Le workflow a refait la même mesure (sans Lighthouse ni axe) au push du tag `v1-final` (`a9c3044`, run
[52025224077](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52025224077)) : toutes les valeurs de M3, M4 et du build sont identiques.

## 1. Ce qui empêche le retour en arrière

| Verrou | Où | Ce qu'il bloque | Mesure protégée |
|---|---|---|---|
| Règles `java:S106` et `java:S4507`, au plus 0 ouverte sur tout le code | `qualite/quality-gate.json` (`regles`), `scripts/sonar_ci.py regles`, job « Analyse : SonarQube API » de `ci.yml` (action 4) | un `System.out`, un `System.err` ou un `printStackTrace` dans l'API | M3 |
| Règles `java:S3776` et `typescript:S3776`, au plus 0 | même fichier, jobs SonarQube API et client (action 23) | une méthode de complexité cognitive au-dessus de 15 | M3 |
| Règles `java:S1541` et `typescript:S1541`, au plus 0 | même fichier (action 27, Rihab) | une méthode de complexité cyclomatique au-dessus de 20 | M3 |
| Condition `sqale_rating` du Quality Gate DomiAffaire | même fichier (action 27, Rihab) | une note de maintenabilité moins bonne que A (ratio de dette ≥ 5 %) | M4 |
| ESLint du client : `no-console` sur tout le client, `no-explicit-any` sur le nouveau code | `scripts/eslint_nouveau_code.py`, job « Analyse : SonarQube client » de `ci.yml` (actions 2 et 5) | un appel à `console`, un `any` sur une ligne ajoutée ou modifiée | M3, M4 |
| Build de production dans le pipeline, budget de style par composant (erreur au-dessus de 4 kB) | job « Build : client web » de `ci.yml`, `angular.json` (action 8) | un build de production en échec, une feuille de style de composant trop lourde | build |
| Images Docker construites par le pipeline | `cd.yml`, `scripts/construire-images.sh` (action 15) | un `Dockerfile` qui ne construit plus | conteneurisation |
| 10 contrôles obligatoires sur `develop` et `main` | règles de branche GitHub (voir `docs/control/partie-wassim.md`) | la fusion d'une PR dont un de ces jobs est rouge | toutes |

L'action 26 (Infrastructure as Code, PR #82) n'ajoute pas de verrou : son workflow `infra.yml` reconstruit la version
actuelle sur un runner vierge quand une PR touche l'environnement, mais il ne fait pas partie des contrôles
obligatoires. Son échec signale une panne de l'environnement, sans bloquer la fusion.

## 2. Re-mesure v1

### 2.1 Outils et réglages

**Mêmes outils, mêmes versions et mêmes réglages que v0** (`docs/mesures/v0/web/m3-m4-v0.md` et `web-v0.md`) :
SonarQube 26.10.0.133078 et profil DomiAffaire restauré depuis `docs/mesures/v0/sonarqube`, même plugin Maven et même
image du scanner (versions lues dans `scripts/preparer-sonarqube.sh`), code pris par `git archive` ; ESLint 8.57.1,
typescript-eslint 5.62.0 et TypeScript 4.9.5 (`outils/eslint-mesure`), même `.eslintrc.json` et mêmes options ; même
commande `grep` ; Node 18.20.8 pour ESLint et le build ; Lighthouse 13.7.0 et axe-core 4.14.1
(`outils/lighthouse-mesure`, mêmes scripts, mêmes 5 pages, preset desktop, 1 passage, cache chaud, `ng serve`).

**Différences avec v0, écrites pour être vérifiées :**

| Élément | v0 | v1 | Effet sur la mesure |
|---|---|---|---|
| Machine des analyses SonarQube, d'ESLint et du build | poste Windows ; valeurs SonarQube retenues : rejeu en conteneur Linux (`m3-m4-v0.md`, « Rejeu sur poste vierge ») | runner GitHub `ubuntu-latest` | aucun attendu sur les comptages ; même environnement Linux que le rejeu retenu pour v0 |
| Issues lues dans SonarQube | toutes (serveur neuf : aucune fermée) | sans les issues fermées (`status` CLOSED) | aucun sur un serveur neuf (workflow) ; évite de compter une issue corrigée si le projet a déjà été analysé |
| Question d'Angular sur les statistiques | répondue à la main par `ng serve` (écrite dans `angular.json`, remis ensuite) | `NG_CLI_ANALYTICS=false` | aucun |
| `any` sur le code nouveau ou modifié | pas de nouveau code | lignes ajoutées ou modifiées entre `v0-baseline` et le commit mesuré (`git diff -U0`, comme `scripts/eslint_nouveau_code.py`) | nouvelle ligne du tableau, sans valeur v0 |
| Commentaires `eslint-disable` | non comptés | comptés à part (ESLint est lancé sans `--no-inline-config`, comme v0) | information |
| Chrome (Lighthouse, axe) | 158 | 159 (mis à jour automatiquement sur le poste) ; Node 22.22.0 pour Lighthouse et axe, comme v0 | les scores peuvent bouger de quelques points |
| Node pour `ng serve` | 18.20.8 | 18.20.8 (copie portable de nodejs.org, empreinte SHA-256 vérifiée) | aucun |
| API de l'application mesurée | JDK 17, `:8080` | JDK 17, `mvnw spring-boot:run` depuis ce dossier, `:8080` | aucun |
| MongoDB de l'application mesurée | `mongo:6.0` | `mongo:6.0` (6.0.28), en mémoire (`--tmpfs`, aucun volume Docker), port 27018 | aucun ; base vide comme à v0 |
| Compte client de test | créé à la main par la page d'inscription | compte jetable créé par l'API (`POST /api/auth/signup`, comme le mode conteneur de v0, `outils/lighthouse-mesure/conteneur.sh`) ; adresse et mot de passe aléatoires et indépendants, gardés en mémoire, jamais affichés ni écrits ; adresse masquée dans les rapports | même rôle `CLIENT`, mais **l'image de profil change** : environ 367 kB à v0 (réponse de `/api/clients/<compte>`, chargée 2 fois), PNG de 1 × 1 pixel (environ 1 kB) à v1. Le poids et la performance des 3 pages `/client/...` ne se comparent donc pas à l'identique (voir 2.5) ; accueil et inscription ne sont pas touchés |

### 2.2 Comment la rejouer

- **M3, M4, ESLint, build de production** (runner, avec le service SonarQube) : workflow `mesure-v1-firas`
  (`.github/workflows/mesure-v1-firas.yml`). Dans la PR, il mesure le commit d'où part la branche ; ce commit compte
  comme mesure officielle avant le tag quand il est écrit dans `COMMIT_OFFICIEL` (en tête du workflow), sinon c'est un
  essai. Après la fusion du workflow, il se lance aussi à la main (« Run workflow », case « officielle »). Run retenu :
  52012303866 (5 min sur le runner). **Premier run en échec : 52011184596.** Le script demandait la version de
  SonarQube 36 secondes après le début du job, avant que le service SonarQube du runner ait fini de démarrer
  (`curl: (56) Connection reset by peer`, puis « SonarQube injoignable »). Corrigé dans `ac8b873` : le script attend
  l'état « UP » (5 min au plus), comme `scripts/preparer-sonarqube.sh`. Aucun seuil ni réglage de mesure n'a changé.
  En local : `MESURE_V1_AVANT_TAG=1 REF=<commit> bash scripts/mesure-v1-firas.sh` (une analyse SonarQube prend plus
  de 20 minutes sur le poste : le runner est préféré).
- **Lighthouse et axe** (poste, comme en v0), dans le même dossier de sorties que l'artefact du runner :
  `PARTIES=web MESURE_V1_AVANT_TAG=1 REF=<commit> bash scripts/mesure-v1-firas.sh`. Le script refuse de mesurer si le
  code du dossier qui sert l'application n'est pas celui du commit mesuré.
- Le tableau est écrit par `scripts/mesure_v1_resume_firas.py`, qui relit les valeurs v0 dans `docs/mesures/v0/web` et
  les valeurs v1 dans les sorties : aucun chiffre n'est recopié à la main. Il signale une partie mesurée sur un autre
  commit. Fichiers bruts : `docs/mesures/v1/web/`, copiés avec `COPIER=1` (artefact du run 52012303866 et sorties
  web du poste) ; journaux `npm ci` retirés ; vérifiés sans jeton, sans mot de passe et sans adresse de compte
  (le compte n'apparaît que sous la forme masquée `compte-client-test`).

### 2.3 Tableau v0 -> v1 -> seuil

Valeurs v0 : `docs/mesures/v0/web/`. Valeurs v1 : `docs/mesures/v1/web/` (run 52012303866). Seuils :
`docs/contrat-qualite.md` (M3, M4) et cible de l'action 8. Tableau recopié de `resume-firas-v1.md`, calculé par le
script à partir des fichiers.

| Mesure | v0 | v1 (`26b4405`) | Seuil | Atteint ? |
|---|---|---|---|---|
| M3 `System.out` / `System.err` dans l'API (S106) | 5 | 0 | 0 | oui |
| M3 `printStackTrace` dans l'API (S4507) | 2 | 0 | 0 | oui |
| M3 Appels `console.*` dans le client (ESLint `no-console`) | 152 (142 `console.log` + 10 `console.error`) | 0 | 0 | oui |
| M3 Complexité cognitive > 15 (S3776), API ; client | 1 ; 1 | 0 ; 0 | 0 | oui |
| M3 Complexité cyclomatique > 20 (S1541), API ; client | 0 ; 0 | 0 ; 0 | 0 | oui (déjà atteint à v0) |
| M4 Ratio de dette technique, API | 2,9 % (A ; 4 772 min ; 5 581 lignes) | 0,3 % (A ; 522 min ; 5 097 lignes) | < 5 % (note A) | oui (déjà atteint à v0) |
| M4 Ratio de dette technique, client | 0,2 % (A ; 2 224 min ; 37 013 lignes) | 0,1 % (A ; 670 min ; 36 725 lignes) | < 5 % (note A) | oui (déjà atteint à v0) |
| M4 `any` dans le code nouveau ou modifié depuis v0 | - (pas de nouveau code) | 6 (sur 527 lignes ajoutées ou modifiées, 68 fichiers) | 0 | **non**, voir 3.1 |
| M4 `any` dans tout le client, ESLint ; `grep` (information) | 405 ; 405 | 392 ; 392 | - | - |
| Commentaires `eslint-disable` dans le client (information) | - | 0 | - | - |
| Build de production Angular | échec, 3 budgets de style dépassés | réussi, 0 erreur ; bundle initial 581,83 kB | build réussi (action 8) | oui |

Fichiers SonarQube lus sur un serveur neuf : aucune issue fermée, les totaux bruts (`total`) sont les mêmes que les
nombres du tableau. Profil DomiAffaire confirmé dans les 2 journaux d'analyse (`sonar-analyse-api.log`,
`sonar-analyse-web.log`).

### 2.4 Ce que montrent M3, M4 et le build

- **M3 : les 5 cibles sont atteintes.** 0 `System.out` ni `printStackTrace` (appels retirés par le découpage de l'action 7, commit `34aff65` ; l'action 4 a rendu les règles S106 et S4507 bloquantes, voir `docs/improve/partie-firas.md`), 0 appel à `console` (action 5),
  0 méthode de complexité cognitive au-dessus de 15 (action 23), toujours 0 au-dessus de 20 en complexité cyclomatique.
- **M4, dette : déjà sous 5 % à v0, encore plus basse à v1** (API 4 772 → 522 min, client 2 224 → 670 min). Cette baisse
  vient de l'ensemble des actions de l'équipe ; elle n'est pas répartie action par action ici.
- **Build de production : réussi** (code de sortie 0, 0 erreur de budget). Il reste 4 avertissements, sans effet sur
  le build : 3 feuilles de style de composant entre 2 et 4 kB (`my-domiciliation-requests` 2,46 kB, `home` 2,64 kB,
  `register` 2,33 kB) et le bundle initial (581,83 kB pour un avertissement à 500 kB ; l'erreur est à 1 MB).

Famille web (pas de seuil dans le contrat : comparaison seulement). Mesurée le 26/12/2026 sur le poste, commit
`26b4405`, **1 seul passage Lighthouse par page, comme à v0**. Fichiers : `docs/mesures/v1/web/` (`lighthouse/`,
`axe/`, `versions-web.txt`) :

| Page | Performance v0 → v1 | Accessibilité | Bonnes pratiques | SEO | CLS | TBT (ms) | Règles axe violées (critiques) v0 → v1 | `<h1>` / `<main>` |
|---|---|---|---|---|---|---|---|---|
| Accueil | 28 → 73 | 90 → 90 | 96 → 96 | 82 → 82 | 0,495 → 0,238 | 671 → 180 | 5 (1) → 5 (1) | non / non → non / non |
| Inscription | 69 → 82 | 92 → 92 | 100 → 100 | 91 → 91 | 0,012 → 0,012 | 565 → 277 | 4 (1) → 4 (1) | non / non → non / non |
| Demande de domiciliation | 72 → 77 * | 88 → 88 | 73 → 77 | 73 → 73 | 0 → 0 | 485 → 120 | 5 (1) → 5 (1) | non / non → non / non |
| Blog | 62 → 66 * | 87 → 88 | 73 → 77 | 82 → 82 | 0 → 0 | 369 → 463 | 6 (1) → 6 (1) | non / non → non / non |
| Espace client | 62 → 82 * | 83 → 83 | 73 → 77 | 82 → 82 | 0 → 0 | 443 → 250 | 9 (2) → 9 (2) | non / non → non / non |

\* Pages `/client/...` : performance non comparable à l'identique (image de profil du compte de test, voir 2.5).

### 2.5 Ce que montre la famille web

- **Performance des pages publiques** (même contenu à v0 et v1) : accueil 28 → 73 et inscription 69 → 82. Sur
  l'accueil, le CLS passe de 0,495 à 0,238 et le blocage du fil principal de 671 à 180 ms ; 0,238 reste au-dessus de
  0,1, la limite que Lighthouse considère comme bonne. **Ce sont des valeurs d'un seul passage par page**, comme à v0 :
  quelques points de variation sont possibles d'un passage à l'autre. **Ce gain n'est attribué à aucune action** :
  aucune analyse n'a relié le CLS ou le temps de blocage à un changement précis du code (le plan ne visait pas la
  performance, et Chrome est passé de 158 à 159).
- **Bonnes pratiques des 3 pages client : 73 → 77.** L'audit « erreurs dans la console » passe : 10, 8 et 8 erreurs à
  v0 (domiciliation, blog, espace client), 0 à v1. Les erreurs de v0 étaient des `TypeError` : lecture de `slice` sur
  la liste des blogs et de `image` sur le profil, avant leur chargement (barre de navigation, page profil, demande de
  domiciliation). Les gabarits de ces 3 composants ont été changés par 2 commits de l'action 5 : `b79cf25` (« profil et
  blogs lus avant leur chargement (TypeError) », par exemple `blogs?.slice(0, 3)`) et `cd5a79a` (« image et nom
  affichés seulement une fois le profil chargé »). Un nouvel audit échoue, `image-size-responsive` : c'est l'image de
  profil de 1 × 1 pixel du compte jetable, affichée en 30 × 30, pas le code.
- **Pages client : poids et performance faussés par le compte de test.** À v0, l'image de profil (environ 367 kB) arrivait
  dans la réponse de `/api/clients/<compte>`, chargée 2 fois ; à v1, elle fait environ 1 kB. Le poids de l'espace client
  passe ainsi de 0,75 à 0,02 Mo sans changement de code. Pour comparer à l'identique, il faudrait refaire ces 3 pages
  avec un compte dont l'image a la même taille qu'à v0.
- **Accessibilité : rien n'a changé.** Les mêmes règles axe sont violées sur les 5 pages, avec le même nombre de
  violations critiques ; toujours aucune page avec `<h1>` ni `<main>`. Aucune action du plan ne visait ces règles : le
  contrat n'a pas de seuil web, et la correction (gabarit commun avec `<main>` et `<h1>`, textes alternatifs, noms des
  boutons) reste à planifier.

## 3. Cibles non atteintes et leur cause

Une seule cible du contrat n'est pas atteinte dans le run officiel 52012303866 : les `any` du code nouveau ou modifié
(3.1). Toutes les autres lignes du tableau 2.3 sont à « oui ». La famille web n'a pas de seuil (2.5).

### 3.1 M4 : 6 `any` dans le code ajouté depuis v0 (seuil : 0)

**Ce que l'outil signale.** ESLint (`no-explicit-any`, mêmes outils et options que v0) trouve 6 `any` sur les lignes
ajoutées ou modifiées depuis `v0-baseline`, tous dans `features/accountant/consultation-validation/outils/` :
`filtre-consultations.pipe.ts` l. 7 (2 fois : paramètre `items` et type de retour de `transform`) et
`filtre-consultations.ts` l. 7, 15, 31 et 32 (élément filtré et listes). Valeur du run officiel 52012303866
(`docs/mesures/v1/web/eslint/eslint-v1.json` et `diff-client-v0-v1.txt`), la même que le contrôle local sur `26b4405`
et que l'essai sur `fa60327`.

**Cause.** Ce code a été fusionné le 14/12/2026 (commit `292a44e`). Le pipeline ne contrôle les `any` du nouveau code
que depuis l'action 2 (24/12/2026), et ce contrôle ne regarde que les lignes de chaque PR : il ne revient pas sur le
code fusionné avant sa mise en place. Le défaut ne vient donc pas d'un contrôle contourné, mais d'un contrôle arrivé
après le code.

**Pourquoi ce n'est pas corrigé maintenant.** Remplacer `any` par un type dans le filtre oblige à typer aussi les
gabarits des 4 listes de consultations qui l'utilisent (essai fait par une IA, Claude, dans une autre conversation, sur une copie jetable du code : sinon, le build échoue). C'est un changement
plus large que les 6 lignes, à faire avec sa propre PR et ses tests, pas dans la clôture.

**Ce qu'il aurait fallu.** Au moment où l'action 2 a ajouté le contrôle, le lancer une fois sur tout le code ajouté
depuis v0 (comme le fait cette re-mesure : `git diff v0-baseline..<commit>`), puis traiter ce qu'il trouvait ; ou
mettre le contrôle en place avant les premières PR de la phase Improve. Leçon pour la suite : un verrou ajouté en cours
de route doit être accompagné d'une mesure de l'existant.

## 4. Limites

- **1 passage Lighthouse par page, comme v0** : les scores peuvent varier de quelques points d'un passage à l'autre.
  Une différence de quelques points n'est pas une preuve d'amélioration, et aucun gain de performance n'est attribué
  à une action ; les règles axe violées sont plus stables.
- **Pages client mesurées avec un compte jetable** : image de profil de 1 pixel au lieu d'environ 367 kB (2.1, 2.5).
- **`ng serve`, comme v0** : le client est mesuré en mode développement pour comparer avec v0, même si le build de
  production réussit maintenant.
- **Base de test presque vide, comme v0** : pas de compte admin, donc aucun blog ; la page du blog est mesurée avec
  une liste vide.
- **Le seuil `any` porte sur le code nouveau ou modifié** : le total sur tout le client est une information, pas un
  seuil.

## 5. Lignes pour `docs/tableau-de-bord.md`

| Caractéristique | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Maintenabilité (Analysabilité) | M3 `System.out` / `printStackTrace` dans l'API | 5 + 2 | 0 + 0 ; `26b4405`, run 52012303866 | 0 | Oui : appels retirés par le découpage de l'action 7 (`34aff65`) ; règles S106 et S4507 bloquantes depuis l'action 4 |
| Maintenabilité (Analysabilité) | M3 appels `console.*` dans le client | 152 | 0 ; `26b4405`, run 52012303866 | 0 | Oui : appels retirés (action 5), `no-console` bloquant sur tout le client |
| Maintenabilité (Analysabilité) | M3 complexité cognitive > 15 (API ; client) | 1 ; 1 | 0 ; 0 ; `26b4405`, run 52012303866 | 0 | Oui : 2 méthodes découpées (action 23), règle S3776 bloquante |
| Maintenabilité (Analysabilité) | M3 complexité cyclomatique > 20 (API ; client) | 0 ; 0 | 0 ; 0 ; `26b4405`, run 52012303866 | 0 | Oui, déjà atteint à v0 ; règle S1541 bloquante (pas de régression) |
| Maintenabilité (Modifiabilité) | M4 ratio de dette (API ; client) | 2,9 % ; 0,2 % (A) | 0,3 % ; 0,1 % (A) ; `26b4405`, run 52012303866 | < 5 % | Oui, déjà atteint à v0 ; baisse due à l'ensemble des actions, non répartie |
| Maintenabilité (Modifiabilité) | M4 `any` dans le code nouveau ou modifié | - | 6 ; `26b4405`, run 52012303866 | 0 | Non : code fusionné le 14/12, avant le contrôle ESLint du nouveau code (action 2) ; le typer oblige à typer les gabarits de 4 listes (3.1) |
| Famille web | Build de production | échec (3 budgets de style) | réussi, 0 erreur ; `26b4405`, run 52012303866 | build réussi | Oui (action 8) ; 4 avertissements restent (2.4) |
| Famille web | Lighthouse performance, accueil (pire page en v0) | 28 | 73 ; `26b4405`, poste | pas de seuil | Meilleure sur 1 seul passage par page ; gain non attribué à une action (2.5) |
| Famille web | Erreurs dans la console, pages client (domiciliation ; blog ; espace client) | 10 ; 8 ; 8 | 0 ; 0 ; 0 ; `26b4405`, poste | pas de seuil | Oui : `TypeError` corrigées par les commits `b79cf25` et `cd5a79a` (action 5) (2.5) |
| Famille web | Pages avec une violation axe critique | 5 / 5 | 5 / 5 | pas de seuil | Inchangé : aucune action ne visait l'accessibilité (2.5) |
