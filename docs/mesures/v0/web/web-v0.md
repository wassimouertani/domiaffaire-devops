# Famille web : Lighthouse, axe et build de production (v0)

**Responsable :** Firas Chabouh · **Version mesurée :** tag `v0-baseline` (commit `84216f3`), client servi par
`ng serve` depuis `../v0`. Aucune ligne du code de l'application n'a été modifiée.

Toutes les valeurs de cette page viennent des fichiers `lighthouse/`, `axe/` et `ng-build-v0.txt` de ce dossier.
Le contrat ne fixe **pas de seuil web** : ces chiffres sont le point de départ pour comparer avec v1.

## 1. Pages mesurées

Chemins pris dans `src/app/app-routing.module.ts` et les modules de routage des fonctionnalités.

| Nom | Chemin | Connexion |
|---|---|---|
| Accueil | `/` | non |
| Inscription | `/register` | non |
| Demande de domiciliation | `/client/domiciliation-request` | compte client |
| Blog | `/client/all-blogs` | compte client |
| Espace client (profil) | `/client/profile` | compte client |

## 2. Outils, versions et réglages (les mêmes en v1)

| Élément | Valeur |
|---|---|
| Lighthouse | **13.7.0** (module Node, configuration `desktop-config` = `--preset=desktop`) |
| axe | **axe-core 4.14.1**, via `@axe-core/puppeteer` 4.14.1 |
| Pilotage du navigateur | `puppeteer-core` 26.0.0, Chrome **158** en mode headless |
| Node pour ces outils | 22.22.0 (Lighthouse 13.7.0 demande Node ≥ 22.19) |
| Application | API v0 (JDK 17) sur `:8080`, MongoDB `mongo:6.0`, client v0 par `ng serve` (Node 18.20.8) sur `:4200` |
| Réglages Lighthouse | desktop, **1 passage par page**, réseau simulé (`rttMs` 40, 10 240 kbit/s, CPU ×1) |
| État du cache | identique pour les 5 pages : les bundles sont déjà en cache (on ouvre `/login` avant de mesurer) |
| Ordre | pages publiques d'abord, puis connexion du compte de test, puis pages `/client/...` |
| Compte | compte client de test créé par la page d'inscription ; adresse et mot de passe passés par variables d'environnement, jamais écrits ; l'adresse est remplacée par `compte-client-test` dans les rapports |

**Pourquoi des scripts au lieu de `npx lighthouse` et `npx @axe-core/cli` :**

- le client v0 garde la session dans `sessionStorage` (`token`, `userRole`), qui est propre à chaque onglet. Avec
  `npx lighthouse`, un nouvel onglet s'ouvre sans session et les pages `/client/...` redirigent vers `/login`. Le
  script `outils/lighthouse-mesure/lh-connecte.mjs` se connecte dans l'onglet comme le fait le client
  (`POST /api/auth/login`), puis lance Lighthouse dans ce même onglet ;
- `@axe-core/cli` demande un ChromeDriver de la version exacte de Chrome. `outils/lighthouse-mesure/axe-pages.mjs`
  utilise le même moteur (axe-core 4.14.1), dans le même Chrome que Lighthouse, sans ChromeDriver.

Commandes (depuis la racine du dépôt, v0 lancée) :

```bash
cd outils/lighthouse-mesure && npm ci && cd ../..
export CHROME_PATH="<chemin de chrome.exe>" LH_EMAIL="<compte de test>"
read -s -p "Mot de passe : " LH_PASSWORD; echo; export LH_PASSWORD
P="accueil:/ inscription:/register domiciliation:/client/domiciliation-request blog:/client/all-blogs espace-client:/client/profile"
MSYS_NO_PATHCONV=1 node outils/lighthouse-mesure/lh-connecte.mjs docs/mesures/v0/web/lighthouse $P
MSYS_NO_PATHCONV=1 node outils/lighthouse-mesure/axe-pages.mjs  docs/mesures/v0/web/axe        $P
```

## 3. Lighthouse (`lighthouse/lh-<page>.report.json` et `.html`, résumé dans `lighthouse/resume-lighthouse-v0.md`)

| Page | Performance | Accessibilité | Bonnes pratiques | SEO | FCP | LCP | TBT | CLS | Poids |
|---|---|---|---|---|---|---|---|---|---|
| Accueil | **28** | 90 | 96 | 82 | 1,6 s | 2,3 s | 670 ms | **0,495** | 1,7 Mo |
| Inscription | 69 | 92 | 100 | 91 | 1,0 s | 1,0 s | 570 ms | 0,012 | 0,7 Mo |
| Demande de domiciliation | 72 | 88 | **73** | **73** | 0,9 s | 0,9 s | 480 ms | 0 | 1,8 Mo |
| Blog | 62 | 87 | **73** | 82 | 1,0 s | 2,6 s | 370 ms | 0 | 0,4 Mo |
| Espace client | 62 | 83 | **73** | 82 | 0,9 s | 2,5 s | 440 ms | 0 | 0,7 Mo |

**Ce que ça veut dire.**

- **L'accueil est la page la plus lente** (performance 28) : la mise en page bouge beaucoup pendant le chargement
  (CLS 0,495, soit près de 5 fois la limite de 0,1 que Lighthouse considère comme bonne) et le fil principal est
  bloqué 670 ms.
- **Les 3 pages de l'espace client ont 73 en bonnes pratiques** : la console contient des erreurs JavaScript, dont
  `TypeError: Cannot read properties of undefined (reading 'image')` dans la barre de navigation (voir
  `../defauts/blog.md`).
- Le client est servi en mode développement (`ng serve`) : les bundles ne sont pas optimisés. On ne peut pas
  mesurer une version optimisée, car le build de production échoue (section 5).

## 4. axe (`axe/axe-<page>.json`)

| Page | Règles violées | Éléments | Critiques | Sérieuses | Modérées | Mineures |
|---|---|---|---|---|---|---|
| Accueil | 5 | 11 | 1 | 0 | 4 | 0 |
| Inscription | 4 | 9 | 1 | 0 | 3 | 0 |
| Demande de domiciliation | 5 | 7 | 1 | 1 | 3 | 0 |
| Blog | 6 | 7 | 1 | 1 | 4 | 0 |
| Espace client | 9 | 14 | 2 | 1 | 4 | 2 |

Règles violées :

| Règle axe | Impact | Pages | Ce qui manque |
|---|---|---|---|
| `image-alt` | critique | accueil, domiciliation, blog, espace client | texte alternatif sur des images |
| `button-name` | critique | inscription | texte lisible sur 2 boutons |
| `aria-required-children` | critique | espace client | éléments enfants exigés par un rôle ARIA |
| `color-contrast` | sérieuse | domiciliation, blog, espace client | contraste suffisant entre texte et fond |
| `landmark-one-main` | modérée | les 5 pages | une zone `<main>` |
| `page-has-heading-one` | modérée | les 5 pages | un titre `<h1>` |
| `region` | modérée | les 5 pages | du contenu hors des zones de repère |
| `heading-order` | modérée | accueil, blog, espace client | niveaux de titres qui sautent |
| `aria-allowed-role`, `presentation-role-conflict` | mineure | espace client | rôles ARIA inadaptés |

**Ce que ça veut dire.** Chaque page a au moins une violation critique : un lecteur d'écran ne peut pas décrire
certaines images ni nommer certains boutons. Aucune page n'a de `<h1>` ni de zone `<main>` : la structure de
toutes les pages est à reprendre au même endroit (gabarit commun), pas page par page.

## 5. Build de production (`ng-build-v0.txt`, étape 8.2)

Commande : `cd ../v0/web-client-07-06-2024 && npx ng build --configuration production` (Angular CLI 15.2.11, Node 18.20.8).

**Résultat : le build échoue** (3 erreurs de budget de style par composant, limite d'erreur 4 kB).

| Fichier CSS | Taille | Avertissement (2 kB) | Erreur (4 kB) |
|---|---|---|---|
| `features/admin/dashboard/deadlines/deadlines.component.css` | 87,74 kB | oui | **oui** |
| `features/home/home.component.css` | 49,20 kB | oui | **oui** |
| `shared/components/footer/footer.component.css` | 47,15 kB | oui | **oui** |
| `features/client/domiciliation/my-domiciliation-requests/…component.css` | 2,46 kB | oui | non |
| `features/register/register.component.css` | 2,33 kB | oui | non |

**Ce que ça veut dire.** v0 ne peut pas être livrée avec la configuration de production. `home.component.css` et
`footer.component.css` contiennent la même feuille de style : le build donne pour les deux fichiers le même
avertissement, aux mêmes lignes (`@import` à la ligne 3809, règle `.grid:after` à la ligne 47). C'est pour cela que l'image Docker v0 utilise la configuration `development`, et que Lighthouse
est mesuré sur `ng serve`.

## 6. Limites

- **1 seul passage Lighthouse par page** : la performance peut varier de quelques points d'un passage à l'autre.
  `scripts/analyse-firas.sh` affiche les scores sans les comparer ; il compare seulement les règles axe violées.
- **Cache chaud pour les 5 pages** : les chiffres ne représentent pas un premier chargement (cache vide), qui est
  plus lent. On a choisi le cache chaud parce que les pages `/client/...` ne peuvent être mesurées qu'après la
  connexion, donc après un premier chargement : c'est la seule façon de mesurer les 5 pages dans les mêmes conditions.
- **Base de test presque vide** : pas d'admin, donc aucun blog ; la page du blog est mesurée avec une liste vide.
- La police Google Fonts est bloquée par le navigateur (`ERR_BLOCKED_BY_ORB`) : son URL contient des attributs
  `_ngcontent-…` ajoutés par Angular dans un `@import` de CSS de composant.
