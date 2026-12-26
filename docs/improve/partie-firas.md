# Phase Improve : partie de Firas Chabouh (actions 2, 4, 5, 8, 15, 23, 26)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`) et part d'un défaut mesuré en phase 2 (`docs/mesures/v0/partie-firas.md`). Pour
chaque action : le défaut, ce qui a été fait côté Qualité (Dr. Ben Abdallah) et côté DevOps (Dr. Kachroudi), et la
preuve dans le dépôt. Une action = une branche `feature/*` = une PR vers `develop`, relue et commentée par un autre
membre.

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche |
|---|---|---|---|---|
| 4 Journalisation de l'API | M3 : 5 `System.out` (S106) + 2 `printStackTrace` (S4507) ; 24 lignes au `grep` du contrat | Journalisation utilisée seulement par endroits (2.3) | 0 et 0, bloquant dans le pipeline ; 0 ligne au `grep` ; erreur 500 journalisée | `feature/4-journalisation-api` |
| 5 Erreurs mal gérées du client | M3 : 152 appels à `console` (ESLint `no-console`) ; blog : page blanche (liste vide, blog inexistant) ; domiciliation : CIN commençant par 0 refusé par l'API, fichier de plus de 10 Mo avec « An error occurred: true » | Traces de débogage à la place d'une gestion des erreurs ; aucun état vide ni d'erreur ; règles différentes entre le client et l'API ; limite de taille non contrôlée par le client | 0 `console`, bloquant sur tout le client ; états chargement / vide / erreur ; même règle de CIN des deux côtés (11 tests) ; taille totale contrôlée avant l'envoi | `feature/5-erreurs-client` (PR #68), `feature/5-suite-etats-saisies` (PR #74 et #81) |
| 23 Méthodes trop complexes | M3 : complexité cognitive > 15 (S3776) : API 1 (`checkDeadlines`, 18), client 1 (`auth.service.ts handleError`, 17) | Une méthode fait tout (conditions imbriquées, code recopié par mode de paiement) | 0 et 0, bloquant dans le pipeline ; comportement inchangé (tests) | `feature/23-complexite-cognitive` |
| 8 Build de production | Famille web : `ng build --configuration production` en échec, 3 budgets de style de composant dépassés (87,74 / 49,20 / 47,15 kB pour 4 kB) | Grosses feuilles importées dans des CSS de composant, recopiées dans chaque composant | Build réussi, 0 erreur de budget, budgets inchangés, bloquant dans le pipeline ; comparaison visuelle faite (API simulée) : 1 régression trouvée (marge des listes de packs) et corrigée, accueil identique à v0 hors police | `feature/8-build-production`, `fix/8-marge-packs` |
| 2 `any` dans la CI | M4 : 405 `any` dans le client (typescript-eslint `no-explicit-any`, et `grep` du contrat) | Aucune règle de typage automatique (2.1) | `any` et `console` interdits sur toute ligne ajoutée ou modifiée, bloquant dans le pipeline ; total du client publié pour information | `feature/2-eslint-ci` |
| 15 Conteneurisation | Audit DevOps : aucun Dockerfile ni fichier compose à `v0-baseline`, MongoDB installé à la main ; à la phase Measure, `compose.yaml` ne lançait que v0 | Environnement monté à la main (H6, H7) | `docker compose up --build -d` lance la version actuelle (projet `domiaffaire-app`), v0 reste mesurable par `infra/env/v0.env` ; images multi-étapes : API 754,8 → 241,1 Mo, client 1437,7 → 131,9 Mo ; API sans root | `feature/15-conteneurisation` (PR #72), `feature/15-suite-essais-docs` |
| 26 Infrastructure as Code | Audit DevOps : aucune description de l'environnement en code ; après l'action 15, une commande différente par environnement et un `.env` à préparer à la main | Environnement monté à la main (H6, H7) | `bash infra/provisionner.sh <environnement>` reconstruit la version actuelle, v0, la mesure et le staging ; vérifié sur un runner GitHub vierge (version actuelle) et en local avec le cache Docker du poste (version actuelle, v0, arrêts) ; essai par un tiers (Wassim) fait : `mesure` en échec sur un écart ISO 5055 gardé tel quel, questions non transmises, critère **non atteint** | `feature/26-iac` (PR #82) |

## Action 4 : la journalisation de l'API (M3 Analysabilité)

**Défaut v0.** SonarQube (profil DomiAffaire) trouve dans l'API 5 `System.out.println` (règle java:S106) et 2
`printStackTrace()` (java:S4507). Le `grep` du contrat en compte 24, parce qu'il lit aussi les lignes en commentaire.
Une trace écrite sur la sortie standard n'a ni niveau, ni date, ni classe d'origine : en cas de panne, on ne peut pas
la retrouver ni la filtrer.

**Ce qui avait déjà changé avant l'action.** Les 7 appels actifs ont disparu avec le découpage de
`DomiAffaireServiceImpl` par Rihab (commit `34aff65`, PR #41, action 7) : les 3 `System.out` de debug des contrôleurs
ont été retirés, et l'export CSV (`ExportCsvService`) journalise ses erreurs avec `log.error`. Rien n'empêchait
pourtant d'en ajouter de nouveaux, et le `grep` du contrat trouvait encore 17 lignes.

**Côté Qualité (correction).**
- `ApiApplication.java` : retrait d'un bloc de **code mort** en commentaire (essais de calcul de TVA et de dates,
  boucle `while (true)`), qui contenait les 17 `System.out` / `printStackTrace` restants. Le commentaire de création
  du compte admin est gardé : il est cité par le rapport du défaut du blog (`docs/mesures/v0/defauts/blog.md`).
- `ApplicationExceptionHandler` (gestionnaire commun de l'action 20) : quand la lecture d'un fichier envoyé échoue
  (`IOException`), l'API renvoyait un 500 sans rien écrire dans son journal. La panne n'était vue que par
  l'utilisateur. La cause est maintenant journalisée avec Slf4j au niveau `ERROR`, avec sa pile d'appels. La réponse
  ne change pas : 500 et `{"message": "Failed to process file."}`.
- Test : `ApplicationExceptionHandlerTest.fichierIllisibleRenvoie500EtJournaliseLaCause` vérifie le code 500, le corps
  et la ligne du journal (niveau, message, exception d'origine), grâce à `OutputCaptureExtension` de Spring Boot.

**Côté DevOps (verrou).** Les deux règles sont ajoutées à `qualite/quality-gate.json`, avec un maximum de 0 sur tout
le code de l'API :

| Règle | Max | Seuil du contrat |
|---|---|---|
| `java:S106` | 0 | M3 : 0 `System.out` / `System.err` |
| `java:S4507` | 0 | M3 : 0 `printStackTrace` (S1148, citée par le contrat, n'existe plus dans SonarQube 26.10 : S4507 la remplace, voir `docs/mesures/v0/partie-firas.md`) |

Le job « Analyse : SonarQube API + ISO 5055 » les contrôle à chaque PR et à chaque push (`scripts/sonar_ci.py
regles`) : une seule occurrence fait échouer le pipeline (code 4), donc la fusion est refusée. Les deux règles sont
déjà actives dans le profil DomiAffaire restauré par le pipeline (`docs/mesures/v0/sonarqube/profil-java-DomiAffaire.xml`).

**Résultat.**

| Mesure | v0 | Après l'action 4 | Seuil | Outil |
|---|---|---|---|---|
| `System.out` / `System.err` actifs (S106) | 5 | **0** | 0 | SonarQube 26.10, job d'analyse de l'API |
| `printStackTrace` actifs (S4507) | 2 | **0** | 0 | SonarQube 26.10, job d'analyse de l'API |
| Lignes trouvées par le `grep` du contrat (commentaires compris) | 24 | **0** | — | `grep -rn "System\.out\|System\.err\|printStackTrace" api/src/main` |
| Erreurs 500 de lecture de fichier journalisées | non | **oui** | — | test unitaire |

**Limites.**
- Les chiffres « après » sont lus dans le pipeline de la PR. La re-mesure officielle, avec les mêmes outils que v0,
  sera faite dans la partie Control.
- Les autres erreurs (404, 400, 401, 403) ne sont pas journalisées : ce sont des refus normaux, prévus par le code,
  et pas des pannes.

## Preuves

Les deux images sont des extraits du journal du pipeline de la PR #62, mis en forme par Claude Code ; ce ne sont pas des captures d'écran de la page GitHub.

- `docs/improve/captures/firas/04-1-regles-s106-s4507.png` : job « Analyse : SonarQube API + ISO 5055 (Quality Gate
  bloquant) », étape « Analyse SonarQube, Quality Gate DomiAffaire et contrôle ISO 5055 » : tableau « Règle /
  Ouverts / Max » avec `java:S106 0 0` et `java:S4507 0 0`, puis « Règles du contrat : tous les seuils sont
  respectés ».
- `docs/improve/captures/firas/04-2-test-journalisation.png` : job « Tests : unitaires (Surefire) », bloc
  `ApplicationExceptionHandlerTest` : la ligne `ERROR … Lecture d'un fichier envoyé impossible` avec
  `java.io.IOException: disque plein`, puis `Tests run: 10, Failures: 0`.

## Action 23 : les méthodes trop complexes (M3 Analysabilité)

**Défaut v0.** SonarQube (profil DomiAffaire, règle S3776, seuil 15) trouve une méthode trop complexe de chaque
côté (`docs/mesures/v0/partie-firas.md`) :
- API : `DeadlineServiceImpl.checkDeadlines`, complexité cognitive **18**. Cette méthode tourne chaque seconde
  (`@Scheduled`) et décide des rappels de paiement et des périodes impayées.
- Client : `auth.service.ts handleError`, complexité cognitive **17**. Elle construit le message d'erreur affiché
  après un échec de connexion.

**Cause.** Une seule méthode fait tout. `checkDeadlines` imbrique une boucle, deux conditions et une cascade
`if / else if` recopiée trois fois (une branche par mode de paiement). `handleError` imbrique quatre niveaux de
conditions autour d'une boucle `for … in` / `hasOwnProperty`. Cette boucle est recopiée dans tout le client :
**59 lignes `hasOwnProperty` dans 31 fichiers** de `src/app` (`grep` du 2026-12-23).

**Côté Qualité (refactoring sans changement de comportement).**
- API : `checkDeadlines` ne garde que le parcours des demandes. Le travail passe dans trois méthodes privées :
  - `rappelSiEcheanceProche` : rappel moins de 5 jours avant la date limite ;
  - `traiterEcheanceDepassee` : période impayée comptée, échéance repoussée ;
  - `repousserEcheance` : un `switch` donne 3, 6 ou 12 mois selon le mode de paiement ; sans mode, les dates ne
    bougent pas, comme en v0.

  Les bascules de `emailSent` sans effet sont retirées : le double `setEmailSent(true)`, et le `false` remis alors
  que la valeur est déjà `false`. Les enregistrements, leur ordre et la valeur enregistrée ne changent pas.
- Client : la boucle devient une fonction partagée et typée, `messageDuCorps(corps: unknown)`, dans
  `core/utils/message-erreur.ts`, avec le préfixe commun `PREFIXE_MESSAGE_ERREUR`. Elle n'utilise pas `any`.
  `handleError` ne fait plus qu'afficher le message, construit par `messageErreur(err)` : 403, puis erreur
  réseau du navigateur, puis corps de la réponse. Les 30 autres fichiers adopteront la fonction à l'action 5 ;
  ici, seul `auth.service.ts` l'utilise.
- Comportement inchangé, et vérifié :
  - `DeadlineServiceImplTest` (tests d'Ines) passe avant le refactoring (10 tests) et après. Trois tests sont
    ajoutés : demande déjà notifiée laissée telle quelle ; échéance dépassée sans mode de paiement ; échéance
    dépassée enregistrée comme en v0. Ce dernier test vérifie que la demande est enregistrée 2 fois et
    l'échéance 1 fois, dans l'ordre demande → échéance → demande, avec `emailSent` à `true` puis `false`.
  - Les 13 tests passent sur le nouveau code **et** sur l'ancienne méthode : ils décrivent bien le comportement
    de v0.
  - Le message de `handleError` a été comparé, ancien et nouveau code, sur 15 corps d'erreur différents
    (objet, texte, tableau, `null`, erreur réseau, 403…) : même texte à l'octet près.

**Côté DevOps (verrou).** Les deux règles sont ajoutées à `qualite/quality-gate.json`, avec un maximum de 0 sur
**tout** le code (et pas seulement le nouveau code) :

| Règle | Max | Partie | Seuil du contrat |
|---|---|---|---|
| `java:S3776` | 0 | api | M3 : 0 méthode de complexité cognitive au-dessus de 15 |
| `typescript:S3776` | 0 | web | M3 : 0 fonction de complexité cognitive au-dessus de 15 |

Les jobs « Analyse : SonarQube API » et « Analyse : SonarQube client » les contrôlent à chaque PR et à chaque push
(`scripts/sonar_ci.py regles`) : une seule méthode au-dessus de 15 fait échouer le pipeline. La règle est déjà
active avec le seuil 15 dans les deux profils restaurés par le pipeline (`docs/mesures/v0/sonarqube/`).

**Résultat.**

| Mesure | v0 | Après l'action 23 | Seuil | Outil |
|---|---|---|---|---|
| Méthodes de l'API au-dessus de 15 (S3776) | 1 (18) | **0** | 0 | SonarQube 26.10, job d'analyse de l'API (PR #63, run `51352246063`) |
| Fonctions du client au-dessus de 15 (S3776) | 1 (17) | **0** | 0 | SonarQube 26.10, job d'analyse du client (PR #63, run `51352246063`) |
| Comportement de `checkDeadlines` | — | inchangé | — | `DeadlineServiceImplTest`, 13 tests sur l'ancien et le nouveau code |
| Message de `handleError` | — | inchangé | — | comparaison sur 15 corps d'erreur |
| Lignes `hasOwnProperty` du code du client (boucle recopiée) | 59 (31 fichiers) | 58 (30 fichiers) | — | `grep -rn "hasOwnProperty" web-client-07-06-2024/src/app` |

**Limites.**
- Le comportement de v0 est gardé, défauts compris : sur une erreur réseau, le message reste « An error occurred:
  true » (le corps est un `ProgressEvent`, dont la seule propriété propre est `isTrusted`), et un corps texte est
  écrit lettre par lettre. Ces messages sont corrigés à l'action 5 : l'action 23 ne change aucun comportement.
- Le client n'a aucun test automatique : la comparaison des messages a été faite par un script hors du dépôt.

**Preuves (captures à faire par Firas sur la page GitHub Actions du pipeline de la PR).**
- `docs/improve/captures/firas/23-1-regles-s3776-api.png` : job « Analyse : SonarQube API + ISO 5055 », tableau
  « Règle / Ouverts / Max » avec la ligne `java:S3776`.
- `docs/improve/captures/firas/23-2-regles-s3776-web.png` : job « Analyse : SonarQube client + ISO 5055 », même
  tableau avec la ligne `typescript:S3776`.
- `docs/improve/captures/firas/23-3-tests-echeances.png` : job « Tests : unitaires (Surefire) », ligne
  `Tests run: 13, Failures: 0` de `DeadlineServiceImplTest`.

## Action 8 : le build de production du client (famille web)

**Défaut v0.** `npx ng build --configuration production` échoue (`docs/mesures/v0/partie-firas.md`,
`web/ng-build-v0.txt`) : 3 feuilles de style de composant dépassent le budget d'erreur de 4 kB d'`angular.json`,
`deadlines` (87,74 kB), `home` (49,20 kB) et `footer` (47,15 kB). v0 ne peut donc pas être livrée en configuration de
production. Le pipeline acceptait cet échec (`continue-on-error` et un simple avertissement).

**Cause.** De grosses feuilles de style sont importées dans des CSS de composant, et Angular les recopie dans le style
de chaque composant :
- `deadlines.component.css` importait la feuille du Gantt (`dhtmlx-gantt/codebase/dhtmlxgantt.css`) ;
- `home.component.css` et `footer.component.css` importaient tous les deux le même thème (TemplateMo « Chain App Dev » :
  `templatemo-chain-app-dev.css`, `animated.css`, `owl.css`), plus deux feuilles distantes (Google Fonts Roboto,
  Font Awesome 5.8.1) et Bootstrap 4.5.2.

**Côté Qualité (correction, un sujet par commit).** Les budgets ne changent pas : c'est le code qui est corrigé.
1. **Gantt** : la feuille passe dans les styles globaux (`angular.json`, après `styles.css`). Le composant est en
   `ViewEncapsulation.None` : la feuille était déjà globale dès l'ouverture de la page. Elle est maintenant chargée dès
   le démarrage, sur toutes les pages ; ses sélecteurs sont propres au Gantt (`.gantt_*`, `.dhx_*`), et ses rares
   sélecteurs génériques (`.buttonBg`, `.chartHeaderBg`, `.gridHoverStyle`, `.gridSelection`) ne sont utilisés par
   aucun gabarit.
2. **Bootstrap 4.5.2** : son `@import` est supprimé de l'accueil et du pied de page, et n'est remis nulle part. Une
   fois les feuilles du thème insérées par Angular, il arrivait après des règles CSS (ligne 3809 du CSS traité) : le
   build le signalait (`All "@import" rules must come first`) et le navigateur l'ignore. Il est retiré **avant** le
   thème : sinon, dans le commit intermédiaire, l'`@import` serait redevenu valide et Bootstrap 4.5.2 se serait
   appliqué.
3. **Thème** : une seule feuille globale, `src/theme-accueil.scss`, charge le thème avec `meta.load-css` sous la
   classe `.theme-accueil`, posée sur l'hôte de `HomeComponent` et de `FooterComponent` (`host: { class: … }`). Comme
   avec l'encapsulation d'Angular, le thème ne touche que ces deux composants : dans le CSS produit, 525 sélecteurs
   commencent par `.theme-accueil` et aucune règle du thème n'en sort (les `html` et `body` sans préfixe viennent de
   Tailwind). Les images du thème sont trouvées et copiées par le build.
   Différence avec l'encapsulation : le thème atteint aussi le composant enfant de l'accueil, `<app-carousel>`. Deux
   règles le touchent : `* { box-sizing: border-box }` (valeur déjà donnée à tous les éléments par Tailwind) et
   `img { width: 100%; overflow: hidden }` (largeur déjà donnée par le carrousel lui-même). Pour l'`overflow`, une
   règle rend aux images du carrousel la valeur du navigateur (`overflow: revert`).
4. **Polices** : Roboto (Google Fonts) et Font Awesome 5.8.1 restent en `@import` dans les deux CSS de composant
   (quelques octets, non insérés par Angular, hors budget). Seuls les `;` de l'URL Roboto sont encodés en `%3B` :
   Angular coupait l'URL à chaque `;` et y insérait `_ngcontent`, et la police était bloquée
   (`ERR_BLOCKED_BY_ORB`, mesuré en v0 dans `defauts/blog.md`). Google Fonts renvoie la même feuille avec `%3B`.
   Elles ne sont **pas** déplacées dans `index.html` : `index.html` charge déjà Font Awesome 6.5.2, et les pages admin
   utilisent des classes `fas` ; Font Awesome 5.8.1 en global changerait leurs icônes, alors qu'en v0 il ne
   s'appliquait qu'une fois l'accueil ou le pied de page affiché.

**Côté DevOps (verrou).** Dans `ci.yml`, le build de production du job « Build : client web (Angular) » n'a plus de
`continue-on-error` ni d'étape d'avertissement, et le téléchargement de `web-dist` dans « Publication : artefact de
build » n'a plus de `continue-on-error` : un budget dépassé ou une erreur de compilation fait échouer le pipeline, et
l'artefact publié contient toujours le client.

**Résultat.**

| Mesure | v0 | Après l'action 8 | Seuil | Outil |
|---|---|---|---|---|
| Build de production | échec | **réussi** | réussi | `npx ng build --configuration production` (Angular CLI 15.2) |
| Erreurs de budget (style de composant, 4 kB) | 3 (87,74 / 49,20 / 47,15 kB) | **0** | 0 | même commande |
| Bundle initial | — (build en échec) | 580,38 kB (160,54 kB compressé) | erreur à 1 Mo | même commande |
| URL Roboto servie | réécrite (`_ngcontent`), bloquée | intacte, 200, 10 polices Roboto chargées | — | Edge sans interface, accueil servi par `ng serve` |
| Build bloquant dans le pipeline | non (`continue-on-error`) | **oui** | — | `ci.yml` |

Avertissements restants (non bloquants) : bundle initial au-dessus de 500 kB ; `home.component.css` (2,59 kB, ses
propres règles), `register` (2,33 kB) et `my-domiciliation-requests` (2,46 kB) au-dessus de 2 kB.

**Affichage : comparaison avant / après.**
- Contrôle fait par une IA, sur une solution équivalente (Gantt et thème en styles globaux, `meta.load-css` sous
  `.theme-accueil`, tous les `@import` retirés des 3 CSS de composant), dans Chrome sans interface, **sans API ni
  internet** : styles calculés identiques sur l'accueil et `/faq` (1440 et 390 px de large) et sur `/login` (1440 px).
  Seul écart : l'`overflow` des images du carrousel, sans effet visible. Sans API, l'accueil n'affichait aucun pack.
- **Comparaison visuelle (captures prises par Claude, IA, avec une API simulée)** :
  - versions : `b4cca69` (avant) et `9817fb5` (fusion de l'action 8), chacune servie par `ng serve` ;
  - navigateur : Edge 159 sans interface, 1440 px de large, internet actif ;
  - données : les mêmes données simulées des deux côtés (packs, profils, 4 blogs, 4 rapports, 4 échéances), avec un
    faux jeton JWT en `sessionStorage` ;
  - pages : accueil (page entière), `/client/all-blogs`, `/admin`, `/admin/deadlines` (Gantt). Les trois dernières
    sont capturées sur la partie visible (1440 × 900), et leur suite est comparée hors capture ;
  - mesures : pixels (pixelmatch) et styles calculés de tous les éléments. Deux prises de la même version donnent
    0 pixel différent.

  | Page | Pixels différents | Cause | Captures |
  |---|---|---|---|
  | Accueil | 0,283 % | police Roboto (texte, pied de page) ; **listes des packs** (ci-dessous) | [avant](captures/firas/08-avant-01-accueil.png), [après](captures/firas/08-apres-01-accueil.png) |
  | `/client/all-blogs` | 0,262 % | police Roboto | [avant](captures/firas/08-avant-02-all-blogs.png), [après](captures/firas/08-apres-02-all-blogs.png) |
  | `/admin` | 0 | — | [avant](captures/firas/08-avant-03-admin.png), [après](captures/firas/08-apres-03-admin.png) |
  | `/admin/deadlines` (Gantt) | 0 | — | [avant](captures/firas/08-avant-04-deadlines.png), [après](captures/firas/08-apres-04-deadlines.png) |

  Contre-épreuve : avec la feuille Google Fonts bloquée, `/client/all-blogs` ne diffère plus d'aucun pixel, et
  l'accueil ne diffère plus que par les listes des packs.
- Police ([relevé réseau](captures/firas/08-reseau-roboto.txt)) :
  - en v0, l'URL Google Fonts réécrite par Angular reçoit un code 400 et le navigateur la bloque. L'accueil était
    pourtant déjà en Roboto, grâce à `assets/dist/css/app.css` (fichiers `v20`) ;
  - après l'action 8, la feuille Google Fonts se charge (200) et apporte la version `v51` : les lettres changent de
    moins d'un pixel.

  C'est la différence attendue et acceptée.
- **Régression trouvée, puis corrigée (`fix/8-marge-packs`)** :
  - constat : sous le dernier élément de chaque liste de packs, `margin-bottom` passait de 0 à 10 px, et les listes
    remontaient de 7 px ;
  - cause (spécificité) : encapsulée, la règle du thème `.pricing-item-pro ul li:last-child` valait (0,5,2) et
    l'emportait sur `.pricing-item-pro ul li` de `home.component.css`, qui vaut (0,4,2). Sous `.theme-accueil`, elle
    ne vaut plus que (0,3,2) et perd ;
  - correction : `home.component.css` redonne la règle `.pricing-item-pro ul li:last-child { margin-bottom: 0; }`
    juste après la règle des `li`. Encapsulée par Angular, elle l'emporte comme en v0. Pas de `!important`, budgets
    inchangés ;
  - vérification (Claude, même protocole, correction appliquée sur `9817fb5`, Google Fonts bloquée) : accueil
    corrigé contre v0, **0 pixel différent**. Dans les styles calculés, il ne reste que le port des URL d'image et
    le nom des `@keyframes`, préfixé par Angular en v0 et global maintenant, sans effet sur l'affichage. Capture de
    l'accueil corrigé, avec les polices : [08-corrige-01-accueil](captures/firas/08-corrige-01-accueil.png).

**Limites.**
- Les 76 `@keyframes` du thème sont maintenant globaux. Noms en double vérifiés par une IA : `flash`
  (`my-domiciliation-requests`) reste préfixé par Angular, et `pulse` (Dropzone) n'est utilisé par aucune page :
  aucun effet.
- Spécificité : l'encapsulation d'Angular ajoutait un attribut à chaque partie d'un sélecteur ; `.theme-accueil`
  n'ajoute qu'une classe. Une règle du thème peut donc perdre contre une règle du composant qu'elle battait en v0.
  La comparaison avec données a trouvé un cas, la marge des listes de packs de l'accueil, corrigé ci-dessus. Les
  états non comparés (survol, mode sombre, largeur mobile, autres données) peuvent en cacher d'autres.
- La comparaison visuelle couvre 4 pages, une largeur (1440 px), le mode clair, un seul jeu de données simulées et
  un navigateur (Edge, moteur Chromium), en mode développement (`ng serve`).
- Le JavaScript de Bootstrap 4.5.2 (`bootstrap.min.js`) est toujours chargé par `home.component.ts` et
  `footer.component.ts`, comme en v0 : hors du sujet de cette action (build et styles).
- Le Dockerfile du client (`docker/v0/web`) n'est pas modifié ici : il sert aussi à v0, dont le build de production
  échoue. Le build de production dans l'image est traité à l'action 15.

## Action 5 : les erreurs mal gérées du client (M3 Analysabilité, défauts du blog et de la domiciliation)

**Défauts v0.**
- **M3, `console` dans le client.** ESLint (`no-console`, outil de mesure v0 `outils/eslint-mesure`) trouve 152 appels
  à `console` (`docs/mesures/v0/partie-firas.md`). Le contrat (`docs/contrat-qualite.md`, M3) annonce 167 : l'écart
  est expliqué dans `docs/mesures/v0/README.md`, section 5 : le `grep` du contrat compte aussi les lignes en
  commentaire, et `no-console` compte tous les appels actifs (142 `console.log` + 10 `console.error` = 152).
  Recompté par Claude sur `v0-baseline` avec `git grep` (fichiers `.ts` de `src`) : 167 lignes `console.log`, dont 25
  en commentaire, donc 142 actives, et 10 `console.error` actifs. Ces traces de débogage tenaient lieu de gestion
  des erreurs : 45 branches `error` ne faisaient qu'un `console.*`, l'utilisateur ne voyait rien.
- **Blog** (`docs/mesures/v0/defauts/blog.md`) : page blanche quand la liste est vide (cas 1) et quand le blog
  n'existe pas (cas 2, l'API répond 404). Captures v0 : `docs/mesures/v0/web/captures/14-blog-liste-v0.png` et
  `15-blog-detail-inexistant-v0.png`.
- **Demande de domiciliation** (`docs/mesures/v0/defauts/defaut-envoi-domiciliation-v0.md`) : cas 4, un CIN qui
  commence par 0 est accepté par le formulaire et refusé par l'API (400 « Invalid CIN ») ; cas 5, au-delà de 10 Mo la
  connexion est coupée sans réponse et le client affiche « An error occurred: true ».

**Côté Qualité (corrections).** Trois PR : #68 (`feature/5-erreurs-client`, fusionnée le 2026-12-26), puis #74
(logout, fusionnée le 2026-12-26) et #81 (la suite), toutes deux sur `feature/5-suite-etats-saisies`.
1. **Erreurs non traitées (PR #68).** Un gestionnaire d'erreurs global (`core/erreurs/gestionnaire-erreurs-global.ts`,
   `ErrorHandler` d'Angular) affiche « Unable to load data. Please try again later. » pour toute erreur HTTP
   qu'aucun composant ne traite. Un intercepteur (`core/erreurs/serveur-injoignable.interceptor.ts`) remplace le
   corps d'une réponse absente (statut 0) par « Server unreachable. Please try again later. » : le message
   « An error occurred: true » du cas 5 disparaît sans modifier les 40 boucles d'affichage recopiées.
2. **152 `console` retirés (PR #68)**, par zone : admin 72, comptable 27, client 27, pages publiques 18, fichiers
   partagés 8. Les branches `error` qui ne faisaient qu'un `console.*` sont supprimées : l'erreur arrive au
   gestionnaire global. Exceptions : la barre de navigation et le layout admin gardent une branche `error` vide et
   commentée (sinon le toast global s'afficherait en plus de celui de la page) ; l'image par défaut de l'inscription
   affiche son propre message.
3. **Défaut de sécurité trouvé en chemin :** `login` et `auth-admin` écrivaient `console.log(this.signinForm.value)`,
   donc l'e-mail et le mot de passe en clair dans la console du navigateur. Retiré ; vérifié par Claude avec une
   connexion simulée (mot de passe factice absent de la console).
4. **Pages qui plantaient avant le chargement des données (PR #68).** Plusieurs gabarits lisaient un profil encore
   vide (`TypeError`) : la détection de changements s'arrêtait et le toast n'était jamais dessiné (barre de
   navigation, layout admin, pages de profil, `domiciliation-request`). Corrigé avec `*ngIf` et `?.`.
5. **Logout des pages de profil du client (PR #74, défaut présent depuis v0).** `update-profile` et
   `change-password` appelaient `logout()` sans `.subscribe()` : le bouton ne déconnectait pas.
6. **États du blog (PR #81).** Composant partagé `shared/components/etat-chargement` : « Loading... » et le message de
   liste vide (`role="status"`), ou le message d'erreur (`role="alert"`). L'état vide dépend de la liste actuelle :
   retirer le dernier favori affiche « No saved blogs yet. ». `all-blogs` charge ses deux listes avec `forkJoin` :
   une seule branche `error`, donc un seul toast même si les deux requêtes échouent. `blog-details` : un 404 n'est pas
   une panne, la page affiche « This blog does not exist or is no longer available. » sans toast ; quand
   l'identifiant change dans l'URL, la page repasse en chargement et la réponse de l'ancien identifiant est ignorée
   (avant, l'ancien blog restait affiché, et une réponse en retard pouvait remplacer le bon blog).
7. **Date des blogs (PR #81, défaut présent depuis v0).** L'API écrit les dates en tableau
   (`WRITE_DATES_AS_TIMESTAMPS`, `WebMvcConfig.java`) ; `blog-details` passait ce tableau au `DatePipe`, qui le refuse
   (erreur `NG02100`, jamais vue en v0 faute de blog dans la base). Fonction typée `core/utils/date-api.ts`
   (`dateDeLApi`) utilisée par `blog-details` et `all-blogs` ; seconde et nanosecondes valent 0 quand Jackson ne les
   écrit pas (tableau de 5 éléments).
8. **CIN (PR #81).** L'API applique maintenant la règle du formulaire : `@Pattern("^\\d{8}$")` et `@NotNull`, même
   message « Invalid CIN » (`DomiciliationPostRequest.java`). L'ancienne classe `[1-2-3-4-5-6-7-8|9]` refusait le 0
   en tête et acceptait `-` et `|`. Les validateurs du formulaire (obligatoire, 8 caractères, chiffres seulement)
   équivalent déjà à `^\d{8}$` : gardés, avec un commentaire. `DomiciliationPostRequestTest` : 11 cas (acceptés :
   `01234567`, `12345678`, `00000000` ; refusés avec un seul message : `null`, 7 et 9 chiffres, lettres, chaîne vide,
   `-1234567`, `|1234567`). Données déjà enregistrées : rien n'est bloqué, la règle ne porte que sur le DTO reçu à
   l'envoi (aucune contrainte sur l'entité, aucune route ne modifie un CIN).
9. **Taille des fichiers (PR #81).** Avant l'envoi, le formulaire additionne les fichiers du parcours choisi ;
   au-delà de 9,5 Mo, il affiche « Files too large: X MB in total, maximum 9.5 MB for all files. Please choose
   smaller files. » et n'envoie rien. `max-request-size=10MB` (`application.properties`) porte sur toute la requête,
   partie JSON et séparateurs compris : 512 Ko de marge.

**Le pipeline rouge de la PR #68 (duplication).** Le run
[51944251564](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51944251564) (commit `b79cf25`) a
échoué sur le Quality Gate du client : `new_duplicated_lines_density = 10,26 %` (12 lignes dupliquées sur 117
lignes nouvelles, seuil 3 %). Cause : l'en-tête des pages de profil était recopié dans 4 gabarits (`update-profile`
et `change-password`, côté client et côté comptable) ; la correction des `TypeError` modifiait 3 lignes dans chaque
copie, et SonarQube compte une ligne nouvelle placée dans un bloc dupliqué comme ligne nouvelle **et** dupliquée.
Correction : l'en-tête est factorisé dans un composant autonome, `shared/components/entete-profil` (une balise par
page au lieu de 45 lignes). Dernier run de la PR #68,
[51962578246](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51962578246) (commit `d9fca67`) :
`new_duplicated_lines_density = 0.0` sur 215 lignes nouvelles, Quality Gate vert. Leçon reprise pour la PR #81 :
les états du blog sont écrits une seule fois, dans un composant partagé.

**Côté DevOps (verrou).** `scripts/eslint_nouveau_code.py` contrôle maintenant `no-console` sur **tout le client**
(`REGLES_TOUT_LE_CLIENT`), et non plus seulement sur les lignes ajoutées ou modifiées ; `no-explicit-any` reste sur
le nouveau code (action 2). Le pipeline applique ainsi ce que le contrat qualité fixe déjà (M3 : 0 `console` dans le
client) ; aucun seuil n'a changé. Le job reste « Analyse : SonarQube client + ISO 5055 », seule l'étape est
renommée. Vérifié par Claude en local : code 0 sur le client actuel ; avec un `console.log` dans un fichier
temporaire non modifié par la branche (supprimé ensuite), code 1 et la ligne est nommée dans le résumé.

**Résultat.**

| Mesure | v0 | Après l'action 5 | Seuil | Outil |
|---|---|---|---|---|
| Appels à `console` actifs dans le client | 152 | **0** | 0 | ESLint `no-console`, outil de mesure v0, tout `src` |
| Lignes `console.log` au `grep` du contrat | 167 | 25, toutes en commentaire | — | `git grep`, fichiers `.ts` de `src` |
| `no-console` bloquant sur tout le client | non | **oui** | — | `ci.yml`, job d'analyse du client |
| Blog, liste vide | page blanche | « No blogs yet. » | — | Edge sans interface, API simulée |
| Blog, API en erreur (500) ou injoignable | page blanche | message dans la page, 1 toast | — | idem |
| Blog inexistant (404) | page blanche | « This blog does not exist or is no longer available. », sans toast | — | idem |
| CIN `01234567` | refusé par l'API (400) | accepté | — | `DomiciliationPostRequestTest` |
| Fichiers de plus de 9,5 Mo au total | connexion coupée, « An error occurred: true » | message clair, aucune requête | — | Edge sans interface, API simulée |
| Réponse absente du serveur (statut 0) | « An error occurred: true » | « Server unreachable. Please try again later. » | — | intercepteur (PR #68) |
| `any` sur tout le client (information) | 405 | 392 | — | ESLint `no-explicit-any` |

**Vérifications faites par Claude (PR #81, en local).** 226 tests unitaires de l'API verts (JDK 17), dont les 11 du
CIN ; les mêmes 11 tests lancés sur l'ancienne règle remise un instant : 5 échecs (`null`, `-1234567`, `|1234567`
acceptés ; `01234567`, `00000000` refusés). SonarQube local (même version et même scanner que la CI) : 0 ligne
nouvelle dupliquée (client 0 sur 137, API 0 sur 54), 0 problème sur les lignes nouvelles. ESLint : 0 problème sur
les lignes modifiées. Complexité cognitive : `submitForm` passe de 5 à 6 (seuil 15). Build de production réussi
(581,83 kB, mêmes 9 avertissements). Essais dans Edge sans interface (client servi par `ng serve` sur le port 4300,
jeton factice, chaque requête vers l'API interceptée et simulée) : les cas du tableau, plus le retrait du dernier
favori, le changement d'identifiant de blog, et les dates en tableau de 7 et de 5 éléments (« Dec 1, 2026 »,
« 10:30 AM »).

**Pipeline de la PR #81, lu par Claude (`gh run view --log`).** Run
[51984957570](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51984957570) (commit `c02c251`,
avant le correctif des dates et ce commit de documentation) : 10 jobs verts, déploiement sauté. Client :
`new_duplicated_lines_density = 0.0` sur 141 lignes nouvelles ; ESLint « aucun problème » sur 6 fichiers modifiés
et `no-console` sur tout le client ; `no-explicit-any` 405 sur tout le client (404 après le correctif des dates).
API : `new_duplicated_lines_density = 0.0` sur 65 lignes nouvelles, Quality Gate vert.

**Pipeline rouge après le correctif des dates (erreur de l'IA, rattrapée par le pipeline).** Run
[51990537067](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51990537067) de la PR #81 (commit
`41bbbce`, après `1130ef4`) : job « Analyse : SonarQube client + ISO 5055 » rouge, seule condition en échec
`new_duplicated_lines_density = 5.59006` (seuil GT 3), 9 lignes nouvelles dupliquées sur 161 ; les autres jobs
sont verts. Cause, trouvée par Claude avec un SonarQube local (même version et même scanner que la CI) croisé avec
les lignes ajoutées par la PR : `all-blogs` et `favorite-blogs` contenaient la même suite de méthodes recopiée
(`saveBlog`, `unsaveBlog`, `isBlogSaved`, `toggleSave`, `handleError`), déjà dupliquée avant l'action 5 mais sur
des lignes anciennes. Dans `all-blogs`, `parseSentDate` séparait cette suite de la fin de `chargerBlogs`. Le
correctif des dates, écrit par Claude, a retiré `parseSentDate` : le bloc recopié s'est étendu à la fin de
`chargerBlogs` et de `getSavedBlogs`, écrites par la PR (`all-blogs` lignes 44 et 46 à 48, `favorite-blogs`
lignes 36 à 40 : 4 + 5 = 9 lignes). Le SonarQube local n'avait pas été relancé après ce correctif. **Rejeté
(décision de Firas) :** déplacer `ngOnInit` entre les deux pour couper la suite ; le code resterait recopié, seul le
calcul serait contourné. **Correction :** classe commune `favorite-blogs/blogs-enregistres.ts` (`BlogsEnregistres`,
classe abstraite `@Directive()`) avec le constructeur, `isBlogSaved`, `toggleSave`, `saveBlog` et `unsaveBlog`
(privées) et le message d'erreur ; les deux composants en héritent et n'ont plus de copie. `any` sur tout le client :
404 → 392. Le message d'erreur de l'enregistrement est le même, sans l'espace final de l'ancienne boucle. Vérifié par
Claude : `tsc` et build de production réussis (581,83 kB, mêmes 9 avertissements) ; ESLint : 0 problème sur les
lignes modifiées par rapport à `develop` ; Edge sans interface (port 4300, API simulée) : enregistrer puis retirer
(icône vide → pleine → vide, 2 toasts), retrait du dernier favori (« No saved blogs yet. »), enregistrement en
erreur 400 et API refusée, retrait en erreur 500 (icône et liste inchangées, 1 toast avec le message de l'API),
0 `TypeError`.

**Pipeline final de la PR #81, lu par Claude (`gh run view`, `gh run view --log`).** Run
[51998240009](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51998240009) (commit `f84a3c3`, après
la classe commune `f3de966`) : 10 jobs verts, déploiement continu sauté (normal sur une PR). Client : Quality Gate
OK, `new_duplicated_lines_density = 0.0` (seuil GT 3), 222 lignes nouvelles, 0 dupliquée ; ESLint « aucun
problème » sur 8 fichiers `.ts` modifiés depuis `c0ddb7c` et `no-console` sur tout le client. API : Quality Gate OK,
`new_duplicated_lines_density = 0.0` sur 65 lignes nouvelles. La PR #81 a été fusionnée dans `develop` le
2026-12-26 (`fa60327`).

**Preuves.** Les quatre captures « après » sont prises par Claude Code avec Edge sans interface (puppeteer-core), sur
le client servi par `ng serve` (port 4300) et une **API simulée** dans le navigateur (réponses écrites par le
script d'essai) : elles montrent l'interface, pas un échange avec la vraie API.
- `docs/improve/captures/firas/05-1-blog-liste-vide.png` : `/client/all-blogs`, liste vide (à comparer avec
  `docs/mesures/v0/web/captures/14-blog-liste-v0.png`).
- `docs/improve/captures/firas/05-2-blog-etat-erreur.png` : `/client/all-blogs`, API injoignable : message dans la
  page et un seul toast.
- `docs/improve/captures/firas/05-3-blog-introuvable.png` : `/client/blog/inexistant`, réponse 404 (à comparer avec
  `docs/mesures/v0/web/captures/15-blog-detail-inexistant-v0.png`).
- `docs/improve/captures/firas/05-4-fichiers-trop-gros.png` : `/client/domiciliation-request`, deux fichiers de 6 Mo
  (chacun sous 10 Mo, 12 Mo au total) : message, aucune requête envoyée.

**Limites.**
- Les 40 boucles d'affichage des erreurs (`for … in err.error`) recopiées dans le client ne sont pas factorisées :
  hors du sujet de l'action (messages), et l'intercepteur suffit pour le statut 0.
- 14 autres composants gardent leur propre copie de `parseSentDate` (consultations, domiciliations, réservations,
  blogs de l'admin et du comptable) : non modifiés. Même code, sans valeur par défaut : un tableau de 5 éléments
  (seconde absente) y donne une date invalide (constaté à la lecture du code, pas essayé dans le navigateur).
- Au-delà de 10 Mo, l'API coupe toujours la connexion sans réponse : un appel direct à l'API, sans passer par le
  formulaire, n'a pas de message clair.
- Erreurs de console déjà présentes en v0 et non corrigées : scripts jQuery et carrousel du pied de page chargés dans
  le désordre (`jQuery is not defined`, `owlCarousel is not a function`, déjà relevées dans `blog.md`).
- À 1366 px, le nom du compte de la barre de navigation chevauche le haut du contenu sur les pages sans titre (déjà
  le cas en v0) : corrigé seulement pour le message de `blog-details` (marge en haut).
- Les essais du navigateur utilisent une API simulée : la re-mesure avec la vraie API et les mêmes outils que v0
  sera faite dans la partie Control.

## Action 2 : aucun `any` dans le nouveau code du client (M4 Modifiabilité)

**Défaut v0.** 405 `any` dans le client (`docs/mesures/v0/partie-firas.md`, M4 ; typescript-eslint
`no-explicit-any` et `grep` du contrat donnent le même nombre). À ces endroits, le compilateur ne contrôle plus les
types : une modification peut casser un appel sans erreur de compilation. La cause, établie à l'Analyze : aucun
linter, et le `tsconfig` permet les `any` explicites. Le seuil du contrat porte sur le **code nouveau ou modifié** :
0 `any`.

**Côté Qualité (mesure, même outil qu'en v0).** Le contrôle reprend l'outil de la mesure v0, `outils/eslint-mesure`
(eslint 8.57.1, @typescript-eslint 5.62.0, typescript 4.9.5), avec la même `.eslintrc.json` (`no-explicit-any` et
`no-console`) et les mêmes options que `scripts/analyse-firas.sh`, plus `--no-inline-config` (voir « Correction
après relecture » plus bas). v0, le pipeline et la re-mesure v1 comptent donc avec le même instrument. Le script
`scripts/eslint_nouveau_code.py <base>` :
1. lance ESLint sur tout `web-client-07-06-2024/src` ;
2. lit les lignes ajoutées ou modifiées entre `<base>` et `HEAD` (`git diff -U0`, fichiers `.ts` ajoutés, modifiés
   ou renommés) ;
3. ne garde que les problèmes situés sur ces lignes (plus une erreur de syntaxe dans un fichier modifié, qui empêche
   l'analyse). C'est la logique du « nouveau code » de SonarQube : toucher un fichier n'oblige pas à nettoyer tout
   l'existant, mais une ligne écrite aujourd'hui ne peut plus contenir de `any` ni de `console` ;
4. affiche `fichier:ligne:colonne règle message` pour chaque problème, puis le total sur tout le client, **pour
   information** (non bloquant) ;
5. se termine avec le code 1 s'il reste au moins un problème dans le nouveau code (2 si l'outil ne peut pas tourner).

`no-console` est contrôlé ici sur le nouveau code seulement ; l'action 5 retire les 152 appels existants et l'étend à
tout le client.

**Côté DevOps (verrou).** Deux étapes ajoutées au job existant « Analyse : SonarQube client + ISO 5055 (Quality Gate
bloquant) » de `ci.yml` (le nom du job ne change pas : les 8 checks obligatoires restent les mêmes) :
`npm ci --prefix outils/eslint-mesure` (cache npm partagé avec le client), puis
`python3 scripts/eslint_nouveau_code.py <base>`. La base est celle de l'analyse SonarQube (`scripts/ci-base.sh` :
le commit de la branche cible pour une PR, le commit d'avant le push sinon). Les deux étapes tournent même si
SonarQube échoue, pour avoir les deux rapports dans le même pipeline. La liste des problèmes est écrite dans le
résumé du job (`$GITHUB_STEP_SUMMARY`).

Commande locale (Git Bash ou PowerShell, à la racine du dépôt) :
`npm ci --prefix outils/eslint-mesure`, puis `python scripts/eslint_nouveau_code.py origin/develop`.

**Résultat (en local, script lancé par Claude sur `feature/2-eslint-ci`).**

| Mesure | v0 | Après l'action 2 | Seuil | Outil |
|---|---|---|---|---|
| `any` sur le nouveau code (depuis `origin/develop`, 4 fichiers `.ts` modifiés) | aucun contrôle | **0** | 0 | `scripts/eslint_nouveau_code.py` (outil v0) |
| `console` sur le nouveau code | aucun contrôle | **0** | 0 | même script |
| `any` sur tout le client (information) | 405 | 411 | — | même outil, tout `src` |
| `console` sur tout le client (information) | 152 | 152 | — (action 5) | même outil, tout `src` |
| Contrôle bloquant dans le pipeline | non | **oui** | — | `ci.yml`, job d'analyse du client |

Le contrôle a aussi été lancé avec `v0-baseline` comme base, pour vérifier qu'il bloque : code de sortie 1 et 6
`any` signalés, tous dans du code écrit après v0 (`consultation-validation/outils/filtre-consultations.ts` et
`filtre-consultations.pipe.ts`, commit `292a44e`, déjà dans `develop`). Ce sont les 6 `any` de plus entre 405 et
411. Ce code n'est pas celui de Firas et n'est pas modifié ici (à signaler à son autrice) ; ces 6 `any` seront dans
le total v1. Le verrou ne les aurait pas laissés passer : il n'existait pas encore quand ils ont été écrits.

**Correction après relecture : contournement par `eslint-disable`.** Une relecture faite par une IA, après
l'ouverture de la PR #65, a trouvé un contournement : un commentaire `// eslint-disable-next-line` au-dessus d'un
`any` faisait passer le contrôle (ESLint applique par défaut les commentaires de configuration écrits dans le code).
Correction : ESLint est appelé avec `--no-inline-config`, qui ignore ces commentaires
([documentation ESLint 8](https://eslint.org/docs/v8.x/use/command-line-interface#--no-inline-config)).
Vérifié en local par Claude, sur un fichier temporaire supprimé après l'essai : sans l'option,
`// eslint-disable-next-line` + `any` et `/* eslint-disable */` + `console.log` donnent 0 problème (code 0) ; avec
l'option, 2 problèmes et le code 1, et le script complet signale les deux lignes (code 1). La comparaison avec v0 reste
valable : aucun fichier `.ts` du client ne contient de commentaire `eslint`, ni dans `v0-baseline` ni aujourd'hui
(`git grep`), et les totaux du client ne changent pas (`no-explicit-any` 411, `no-console` 152).

**Preuve du verrou dans le pipeline.** Résultats lus dans les journaux GitHub Actions des deux PR (job « Analyse :
SonarQube client + ISO 5055 (Quality Gate bloquant) ») :

| PR | Run | Commit analysé | Étape ESLint du nouveau code | Total du client (information) | Job d'analyse du client |
|---|---|---|---|---|---|
| [#65](https://github.com/wassimouertani/domiaffaire-devops/pull/65), action 2 (base `feature/8-build-production`) | [51387902306](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51387902306) | `c7d652b` | 0 fichier `.ts` modifié depuis `4c26766` : aucun problème | `no-explicit-any` 411, `no-console` 152 | **vert** (Quality Gate vert aussi) |
| [#66](https://github.com/wassimouertani/domiaffaire-devops/pull/66), démonstration `demo/2-any-rouge` (base `feature/2-eslint-ci`, jamais fusionnée) | [51389195220](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51389195220) | `018c41f` | 2 problèmes : `demo-any.ts:1:32` et `demo-any.ts:3:42` (`@typescript-eslint/no-explicit-any`), code de sortie 1 | `no-explicit-any` 413, `no-console` 152 | **rouge**, à cause de l'étape ESLint seule (Quality Gate vert dans le même job) |

La branche de démonstration ajoute un fichier `demo-any.ts` de 3 lignes : un `any` simple (ligne 1), et un `any`
précédé de `// eslint-disable-next-line @typescript-eslint/no-explicit-any` (ligne 3). Les deux sont signalés : le
contournement corrigé plus haut est bien bloqué dans le pipeline. Le build du client reste vert (le fichier n'est
importé nulle part). La PR #66 est fermée après les captures, sans supprimer la branche.

Dans les deux runs, le job « Sécurité / Dépendances (Trivy 0.77.0, npm audit) » est aussi rouge : échec lié à la CVE
Tomcat (CVE-2026-118028, `tomcat-embed-core`), sans lien avec l'action 2 ; à corriger avant toute fusion.

**Captures de Firas** (`docs/improve/captures/firas/`) : `02-1-pr-eslint-vert.png` (onglet Checks de la PR #65,
dernier run sur `929b334` : 11 checks verts), `02-2-demo-any-rouge.png` (résumé du run de la PR #66 : tableau
ESLint, 2 problèmes), `02-3-demo-any-journal.png` (journal de l'étape ESLint de la PR #66, code de sortie 1).
Extraits bruts des journaux, copiés par Claude avec `gh run view --log` : `02-1-pr-eslint-vert.txt` (run
51947222925, étape ESLint de la PR #65) et `02-3-demo-any-journal.txt` (run 51389195220, PR #66).

**Limites.**
- Une ligne déplacée ou réindentée compte comme modifiée : un `any` ancien sur cette ligne est alors signalé. C'est
  voulu (la ligne est réécrite, elle doit être typée), et c'est aussi le comportement de SonarQube.
- Un `any` retiré n'est pas compté : seul le total, publié pour information, montre la baisse.
- Le contrôle porte sur les fichiers `.ts` de `src` (comme la mesure v0), pas sur les gabarits HTML.

## Action 15 : la conteneurisation (énoncé §4.4)

**Défaut v0.** À `v0-baseline`, aucun `Dockerfile` ni fichier compose ; MongoDB est installé à la main sur
`localhost:27017` (`docs/audit-devops.md`, ligne « Conteneurisation ») : un seul membre pouvait lancer l'application.
À la phase Measure, Wassim a ajouté un environnement Docker **de mesure** (`docker/v0/`, `compose.yaml`), qui
construit seulement le code du tag `v0-baseline`. Avant cette action, il restait donc :
- `docker compose up --build` lançait v0, jamais la version actuelle ;
- image de l'API sur `eclipse-temurin:17-jre-jammy`, utilisateur `app` créé par `useradd` ; image du client en
  configuration `development` ;
- `mvn -B -DskipTests package` : sur le code actuel, les tests tournaient quand même dans l'image (voir plus bas).

Cause, établie à l'Analyze (action 15, `docs/analyze/chapitre-analyze.md` §5) : environnement monté à la main (H6,
H7). Cible : `docker compose up` démarre la version actuelle ; taille des images avant / après portée au tableau de
bord ; configuration sensible en variables d'environnement.

**Côté DevOps (§4.4).** Commits de la PR #72 (`feature/15-conteneurisation`, fusionnée dans `develop`) :
- **Dockerfiles déplacés** de `docker/v0/{api,web}` vers `docker/api` et `docker/web` (fichiers identiques) : un seul
  Dockerfile par image pour v0, le lancement local et le staging (`scripts/construire-images.sh`, filtre `paths` de
  `cd.yml`).
- **`compose.yaml`** lance la version actuelle, projet compose `domiaffaire-app` : le code vient de `./api` et de
  `./web-client-07-06-2024` (contextes nommés `code`, variables `CODE_API` et `CODE_WEB`), MongoDB garde ses données
  dans le volume `domiaffaire-app_mongo-data`. Configuration de l'API en variables d'environnement : `JWT_SECRET`
  (obligatoire : sans lui, Compose refuse de démarrer), `ACCOUNTANT_SIGNUP_CODE` (vide : inscription comptable
  refusée), `CORS_ORIGIN`, `SPRING_MONGODB_HOST` (Spring Boot 4) et `SPRING_DATA_MONGODB_HOST` (Spring Boot 3.1,
  v0). Toutes sont décrites dans `.env.example` ; le `.env` n'est jamais commité.
- **v0 reste mesurable** par `infra/env/v0.env`, sans secret : `COMPOSE_PROJECT_NAME=domiaffaire` (mêmes conteneurs,
  réseau et volumes qu'à la phase Measure), code pris sur GitHub au tag `v0-baseline`, `NG_CONFIG=development`,
  `IMAGE_JRE=eclipse-temurin:17-jre-jammy`, `API_URL=http://api:8080`. Commande :
  `docker compose --env-file .env --env-file infra/env/v0.env up --build -d`. Les deux projets ne partagent ni
  conteneur ni volume : la base de v0 n'est jamais celle de la version actuelle. Ce fichier est la première brique de
  l'action 26.
- **Sécurité de la mesure** : sans `infra/env/v0.env`, le service `analyse` vise
  `http://v0-non-lancee.invalid:8080` (domaine réservé par la RFC 2606) : les tests HTTP sont sautés au lieu de
  mesurer la version actuelle par erreur.
- **Image du client** : `ARG NG_CONFIG=production`, puis `npx ng build --configuration "${NG_CONFIG}"`. La version
  actuelle et le staging sont construits en production (le build de production passe depuis l'action 8) ; v0 garde
  `development`, car son build de production échoue.
- **Image de l'API** : image d'exécution `eclipse-temurin:17-jre-alpine` par défaut (`ARG IMAGE_JRE` avant le premier
  `FROM`, [documentation Docker](https://docs.docker.com/reference/dockerfile/#understand-how-arg-and-from-interact)),
  jammy pour v0 ; utilisateur non root donné par son numéro, `USER 10001:10001`, la même ligne pour jammy et alpine
  ([bonne pratique Docker](https://docs.docker.com/build/building/best-practices/#user)) ;
  `-Dmaven.test.skip=true` au lieu de `-DskipTests` (voir « Correction » plus bas).
- **`scripts/taille-images.sh`** : construit l'étape de build seule (`--target build`) et l'image finale, et écrit le
  tableau des tailles.

PR #76 (`feature/15-suite-essais-docs`) : commandes de v0 et de SonarQube mises à jour dans le README,
`docs/mesures/v0/`, `protocole.md` et les messages des scripts (commit `4ca5dcc`). PR des résultats : les essais,
SonarQube démarré seul (`--profile sonarqube up -d sonarqube`, voir l'essai 7) et ce document.

**Côté Qualité.**
- **Mesure reproductible** : v0 se construit toujours depuis le tag, avec les mêmes paramètres qu'à la phase Measure.
  Comparé avant et après l'action (`docker compose config`) : seuls changent les 2 paramètres de build (même
  résultat qu'avant) et 3 variables d'environnement que le code de v0 ne lit pas. Dans l'image de v0, seul
  l'utilisateur change (`app` → 10001) ; le JAR est le même. `docker compose run --rm analyse` mesure toujours v0.
- **Taille des images** (ISO 25010, Portabilité ; ligne du [tableau de bord](../tableau-de-bord.md)), mesurée une
  fois sur le commit `0cdbdb0` ([détail](conteneurisation/taille-images.md)) :

| Image | Avant : étape de build seule | Après : image finale | Réduction |
|---|---|---|---|
| API, exécution jammy (v0) | 754,8 Mo | 327,5 Mo | −56,6 % |
| API, exécution alpine (version actuelle, staging) | 754,8 Mo | 241,1 Mo | −68,1 % |
| Client web (production) | 1437,7 Mo | 131,9 Mo | −90,8 % |

- **Moindre privilège** : l'API ne tourne plus en root ni sous un compte créé dans l'image (`uid=10001`, vérifié dans
  le conteneur).

**Correction trouvée pendant l'action : les tests tournaient dans l'image.** Le journal du `docker build` de l'API
(code actuel) montrait 215 tests lancés malgré `-DskipTests` : `api/pom.xml` fixe `<skipTests>${skipUTs}</skipTests>`
dans Surefire, et cette valeur passe avant la propriété `-DskipTests`. Correction : `-Dmaven.test.skip=true`, lu par
Surefire, Failsafe et le compilateur des tests. Preuve : le job « essai » de `cd.yml` (PR #72) n'a plus aucune ligne
« Tests run » ([15-1](captures/firas/15-1-essai-cd-alpine.txt)). Sans effet sur v0 (aucun test). Le job « Build :
API » de `ci.yml` a le même défaut ; il n'est pas modifié ici (à signaler à Ines).

**Essais (lancés le 2026-12-26 dans le dossier de travail de Firas, sauf mention).**

| N° | Essai | Résultat | Preuve |
|---|---|---|---|
| 1 | Job « essai » de `cd.yml` sur la PR #72 (images construites, déployées, smoke test) | réussi : image alpine, aucun test dans le build, `ng build --configuration "production"`, smoke test 4/4 | [15-1](captures/firas/15-1-essai-cd-alpine.txt) |
| 2 | `bash scripts/taille-images.sh`, commit `0cdbdb0` | réussi (10 min 6 s), tableau ci-dessus | [15-2](captures/firas/15-2-taille-images.txt) |
| 3 | `docker compose up --build -d` (version actuelle) | réussi : 3 conteneurs, MongoDB `healthy`, smoke test 4/4, `uid=10001`, Alpine Linux v3.24, Temurin 17.0.21.1, API démarrée en 32,5 s sans ligne `ERROR` ni `WARN` ; volume `domiaffaire-app_mongo-data` | [15-3](captures/firas/15-3-version-actuelle.txt) |
| 4 | Inscription puis connexion d'un client dans le navigateur (fait par Firas) | réussi : l'espace client s'ouvre, le profil affiche le nom et le prénom ; compte trouvé dans MongoDB (rôle `CLIENT`, activé ; projection sans mot de passe) | [15-4 txt](captures/firas/15-4-compte-client.txt), [15-4 png](captures/firas/15-4-connexion-client.png) |
| 5 | `docker compose down` (sans `-v`) puis `up -d` | réussi : volume gardé, smoke test 4/4, compte toujours présent ; reconnexion de Firas réussie avec le même compte | [15-5 txt](captures/firas/15-5-persistance.txt), [15-5 png](captures/firas/15-5-reconnexion-apres-redemarrage.png) |
| 6 | v0 : `docker compose --env-file .env --env-file infra/env/v0.env up --build -d`, version actuelle arrêtée avant | réussi (code 0, 1221 s sans cache) : image jammy, `-Dmaven.test.skip=true`, `ng build --configuration "development"` ; `/api/visitors/packs` 200 (v0 n'a pas d'actuator), client 200 avec `<app-root>`, `uid=10001`, Ubuntu 22.04.5, Spring Boot 3.1.10 ; projet `domiaffaire`, volume `domiaffaire_mongo-data`, séparé de celui de la version actuelle | [15-6](captures/firas/15-6-v0.txt) |
| 7a | Mesure depuis le worktree de Firas : SonarQube (`--profile sonarqube up -d`), puis `run --rm analyse scripts/analyse-wassim.sh` | **échec** (code 1, 630 s) : `fatal: not a git repository: /repo/C:/…/.git/worktrees/action15`, puis `tar: This does not look like a tar archive` ; `docs/mesures` inchangé | [15-7a](captures/firas/15-7a-analyse-echec-worktree.txt) |
| 7b | Même mesure depuis un **clone normal** : `--profile sonarqube up -d sonarqube`, puis `run --rm analyse scripts/analyse-wassim.sh` | SonarQube seul démarré (conteneurs de v0 non recréés, même date de création) ; 6 comparaisons « identique » (Gitleaks, CWE-798 API et client, tests HTTP S3 sur v0 : 5/5 refusés, S4 CVSS ≥ 9 : 22, `bypassSecurityTrustHtml`) et 2 « DIFFÉRENT » : npm audit et Trivy, que le script attribue à la base de vulnérabilités du jour ; d'où le code 1 (3088 s) ; `docs/mesures` inchangé | [15-7b](captures/firas/15-7b-analyse-v0.txt) |
| 7c | Même mesure **sans** `infra/env/v0.env` : `docker compose run --rm analyse scripts/analyse-wassim.sh` (projet `domiaffaire-app`) | réussi : tests HTTP sautés (« API injoignable ou JWT_SECRET absent : partie sautée », adresse `v0-non-lancee.invalid`) : la version actuelle n'est jamais mesurée par erreur ; mêmes 2 « DIFFÉRENT » permis (npm audit, Trivy), code 1 (1068 s) ; `docs/mesures` inchangé | [15-7c](captures/firas/15-7c-analyse-sans-v0env.txt) |
| 8 | Arrêt : `docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube down` (sans `-v`) | réussi (code 0) : 5 conteneurs et le réseau du projet `domiaffaire` retirés, les 10 volumes `domiaffaire*` toujours là, ports 8080, 4200 et 9000 libres | [15-8](captures/firas/15-8-arret.txt) |

Les données saisies pour les essais 4 et 5 (nom, adresse `essai15@example.com`, téléphone, date de naissance) sont
fictives. La capture `15-5` a été recadrée en haut par Firas pour enlever la barre de partage d'écran du navigateur,
sans autre changement.

**Échec de l'essai 7a : la mesure demande un clone normal.** Le dossier de travail de Firas est un `git worktree` :
son `.git` n'est pas un dossier mais un fichier qui pointe vers un chemin Windows
(`gitdir: C:/…/.git/worktrees/action15`). Le service `analyse` monte le dépôt sur `/repo` dans un conteneur Linux, où
ce chemin n'existe pas : `git rev-parse` puis `git archive` échouent, et la préparation de SonarQube s'arrête. Ce
n'est pas un défaut du code de l'action 15 (même résultat avant elle, dans n'importe quel worktree). Effet de bord :
avant d'échouer, `scripts/preparer-sonarqube.sh` avait remplacé le mot de passe `admin` du SonarQube neuf par une
valeur aléatoire non gardée ; les 4 volumes SonarQube de ce premier essai ont été supprimés (accord de Firas) avant
l'essai 7b. Solution, appliquée à l'essai 7b et écrite dans `docs/mesures/v0/README.md` (« Refaire toutes les
mesures ») : un clone normal, SonarQube lancé avant, `SONAR_ADMIN_PASSWORD` donné en variable sur un serveur neuf.
Le script de l'action 26 (`infra/provisionner.sh mesure`, PR #82) refuse la mesure dans un worktree.

**SonarQube démarré seul.** L'essai 7a a montré que `… --profile sonarqube up -d` lance aussi l'API, le client et
MongoDB de v0 (ports 8080 et 4200), car ces services n'ont pas de profil. La commande devient
`… --profile sonarqube up -d sonarqube` (le service nommé et sa base, `sonar-db`, par `depends_on`) dans le README,
`docs/mesures/v0/README.md`, les commentaires de `compose.yaml`, `infra/env/v0.env` et de 3 scripts, et le message
d'erreur de `scripts/preparer-sonarqube.sh`. Vérifié à l'essai 7b : seuls `sonar-db` et `sonarqube` sont créés.

**Limites.**
- **Pas encore d'essai sur un poste vierge** : les essais sont faits dans le dossier de travail de Firas, avec le
  cache Docker de son poste. L'essai sur le PC d'un autre membre est celui de l'action 26 : fait par Wassim, sur un PC
  qui avait déjà des images DomiAffaire ; critère non atteint (voir « Action 26 »).
- Le serveur nginx de l'image du client tourne en root (image `nginx:1.27-alpine` inchangée) : décision de Firas,
  laissé tel quel ; une image `nginx-unprivileged` sur le port 8080 serait la suite.
- Pas de `.dockerignore` : avec un contexte nommé (`--build-context code=…`), seuls les fichiers lus par les `COPY`
  sont envoyés au moteur de build ; le dossier du Dockerfile ne contient que lui (et `nginx.conf`).
- L'export CSV de 3 contrôleurs écrit dans un chemin Windows écrit en dur (`C:/Users/ouert/…`) : il échoue dans tout
  conteneur ; l'erreur est journalisée et la requête continue. Hors du sujet de cette action (aucune fonctionnalité
  modifiée), signalé ici.
- Version actuelle et v0 utilisent les mêmes ports (8080 et 4200) : une seule à la fois, comme le staging. Le client
  appelle l'API sur `http://localhost:8080`, adresse écrite dans son code.

## Action 26 : l'Infrastructure as Code (énoncé §4.6)

**Défaut v0.** Plan d'action (`docs/analyze/chapitre-analyze.md` §5, action 26) : « Environnement non
reconstructible », aucune description de l'environnement en code (audit DevOps). Cause : environnement monté à la
main (H6, H7). Cible : **un tiers reconstruit l'environnement d'exécution et l'environnement de mesure sans poser de
question.** Après l'action 15, les briques existaient (`compose.yaml`, `infra/env/v0.env`, `compose.staging.yaml`,
`scripts/deploy.sh`, service `analyse`), mais chaque environnement avait sa propre commande, et il fallait savoir :
- préparer `.env` à la main (clé JWT) ;
- libérer les ports 8080 et 4200 ;
- démarrer SonarQube avant les mesures ;
- partir d'un clone normal (échec 7a de l'action 15).

**Problème.** Sans ces connaissances, un nouveau venu devait poser des questions à l'équipe : c'est exactement ce que
le critère interdit.

**Solution, côté DevOps (§4.6).** Commits de la PR #82 (`feature/26-iac`) :
- **`infra/provisionner.sh`** (`d6886ed`) : `bash infra/provisionner.sh <actuelle | v0 | staging [version] | mesure>
  [--arret]`. Dans l'ordre, le script :
  1. vérifie les outils (bash 4, git, curl, Docker qui répond, Docker Compose 2.17 ou plus) ;
  2. vérifie les ports (8080 et 4200 ; 9000 pour `mesure`) : libres, ou tenus par ce même environnement. Sinon, il
     donne la commande d'arrêt et n'arrête rien lui-même ;
  3. crée `.env` depuis `.env.example` s'il manque : `JWT_SECRET` (48 octets) et `ACCOUNTANT_SIGNUP_CODE` tirés au
     hasard, jamais affichés. Un `.env` existant n'est jamais modifié ;
  4. lance l'environnement avec les fichiers déjà dans le dépôt (`compose.yaml`, `infra/env/v0.env`,
     `compose.staging.yaml`, `scripts/construire-images.sh`, `scripts/deploy.sh`, service `analyse`) ;
  5. finit par un contrôle : smoke test, routes de v0 (qui n'a pas d'actuator), ou comparaison des mesures.

  `--arret` fait seulement un `docker stop` : aucun volume ni conteneur n'est supprimé. Codes de sortie : 0 réussi,
  1 échec (avec la marche à suivre), 2 mauvais usage. Les réglages repris d'Internet sont cités en tête du script.
- **Bilan de la mesure** (`e8f64d9`). Chaque `scripts/analyse-*.sh` sort en erreur dès qu'un chiffre diffère de
  `docs/mesures/v0/`. Le script lit donc toute la sortie :
  - **réussite** si les seuls écarts sont `S4 npm audit` et `S4 Trivy`, qui dépendent de la base de vulnérabilités
    du jour et non du code de v0 (constaté à l'essai 7b de l'action 15) ;
  - **échec** sur tout autre écart, sur un script arrêté avant sa ligne `== Terminé`, ou sur des mesures sans résumé.
- **Workflow `.github/workflows/infra.yml`** (`155460e`). Il se lance sur une PR qui touche l'environnement
  (`infra/**`, `compose*.yaml`, `docker/**`, `.env.example`, les 3 scripts de lancement) et à la main. Sur un runner
  GitHub vierge, il fait :
  1. le contrôle de syntaxe (`bash -n` et `docker compose config -q` pour les 4 configurations) ;
  2. un premier passage sans `.env` ;
  3. un second passage de la même commande : `.env` ne doit pas changer (empreinte `sha256`) et le smoke test doit
     repasser ;
  4. l'arrêt, avec le volume MongoDB qui doit rester.

  v0 se reconstruit seulement en lancement manuel (case à cocher, environ 20 min). Ces jobs ne font pas partie des
  8 checks obligatoires.
- **`infra/README.md`** (`a982419`, `bb037a5`). Le guide décrit :
  - les 4 environnements (contenu, projet compose, ports, volume, durée du premier lancement) ;
  - les prérequis ;
  - un pas à pas avec le résultat attendu de chaque étape ;
  - ce que garantit le script ;
  - les pannes fréquentes.

  Le README principal y renvoie (« Démarrage rapide »).
- **Paramètres par environnement** : `infra/env/v0.env` (action 15, sans secret) reste le seul fichier. Un fichier
  pour la version actuelle répéterait les valeurs par défaut de `compose.yaml`, et le staging ne prend qu'un numéro de
  version.
- **Fiche de l'essai par un tiers** : [`docs/improve/iac/fiche-essai-tiers.md`](iac/fiche-essai-tiers.md) (`c8a72b5`).

**Côté Qualité.**
- **Mesure reproductible.** L'environnement de mesure (v0, SonarQube, service `analyse`) se reconstruit en une
  commande. Le script refuse les cas qui fausseraient la mesure :
  - un `git worktree` ;
  - `docs/mesures` déjà modifié ;
  - un mot de passe SonarQube absent ou hors des règles.

  Il compare chaque chiffre à `docs/mesures/v0/` et vérifie que `docs/mesures` n'a pas changé.
- **Portabilité (installabilité, ISO 25010).** C'est la ligne « Lancement de l'application par `docker compose up` »
  du [tableau de bord](../tableau-de-bord.md). Le critère mesurable de l'Analyze est 0 question posée par le tiers et
  7 étapes réussies sur 7 (fiche).

**Commandes** (Git Bash sous Windows, ou Linux, à la racine d'un clone) :

```bash
bash infra/provisionner.sh actuelle              # version actuelle ; arrêt : bash infra/provisionner.sh actuelle --arret
bash infra/provisionner.sh v0                    # version de départ (tag v0-baseline)
read -rsp "Mot de passe admin SonarQube : " SONAR_ADMIN_PASSWORD; echo
export SONAR_ADMIN_PASSWORD
bash infra/provisionner.sh mesure                # v0 + SonarQube + toutes les mesures v0 (clone normal)
bash infra/provisionner.sh staging 1.0.120       # images publiées ; sans version : images construites ici
```

**Vérifications réellement faites.**

| Vérification | Par qui, comment | Résultat | Source |
|---|---|---|---|
| Workflow `infra` sur un runner GitHub vierge, commit `1287dd2` | GitHub Actions ; journal lu par Claude (`gh run view --log`) | réussi en 3 min 52 s : syntaxe et 4 configurations valides ; 1er passage : ports libres, `.env` créé, smoke test 4/4 ; 2e passage : ports « tenus par ce même environnement », « .env présent, non modifié », smoke test 4/4, `.env inchangé` ; arrêt : volume `domiaffaire-app_mongo-data` toujours présent ; job v0 sauté (pas de lancement manuel) | [run 52000138066](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52000138066) |
| Même workflow sur `c8a72b5` et `bb037a5` | GitHub Actions ; jobs lus par Claude (`gh run view`) | job « version actuelle » vert, job v0 sauté | [51985201859](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51985201859), [51988110646](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/51988110646) |
| Bilan de la mesure (`bilan_mesures`) | Claude, en local (Git Bash) : fonction extraite du script et lancée sur le journal réel de l'essai 7b de l'action 15, puis sur 3 copies modifiées à la main (fichiers temporaires hors du dépôt) | journal réel (écarts npm audit et Trivy, code 1) : réussite, code 0 ; un autre « DIFFÉRENT » ajouté : échec, code 1 ; ligne `== Terminé` retirée : échec « plantage », code 1 ; journal 7a (sans résumé) : échec, code 1 | [15-7b](captures/firas/15-7b-analyse-v0.txt), [15-7a](captures/firas/15-7a-analyse-echec-worktree.txt) |
| Syntaxe du script | Claude, en local : `bash -n infra/provisionner.sh` | aucune erreur | — |
| Cas d'erreur du script, **avec de faux `docker`, `curl` et `git`** (aucun conteneur, aucun port) | Claude, en local (Git Bash), sur les fichiers avant leur commit (`d6886ed` à `c8a72b5`, puis `e8f64d9`) | 33 essais sur 33, puis 41 sur 41 après la correction du bilan : Docker absent ou arrêté, Compose 2.12 refusé, port tenu par un autre environnement ou par le même, `.env` avec `JWT_SECRET` vide, création de `.env` sans afficher les valeurs, `mesure` refusée dans un worktree, mot de passe SonarQube absent ou trop simple, arrêt sans `.env` et jamais `rm`, `down`, `volume` ni `prune`, bilan de la mesure (code 0, écarts permis, autre écart, plantage). Le faux `up` était refusé : le parcours normal (`up`, smoke test) n'y est essayé que pour `mesure` | sortie dans un dossier temporaire, non commitée |
| **Vrai Docker, en local** : `actuelle`, 1er passage, sans `.env` | Claude, sous Git Bash (Windows 10, Docker 29.4.1, Compose 5.1.3), dossier `action26` (worktree), commit `1e88ff3`. **Le cache Docker du poste de Firas existait** (couches des essais de l'action 15) : ce n'est pas un poste vierge | code 0, 343 s : ports libres, `.env` créé sans affichage, compilation de l'API et `ng build` refaits (dépendances Maven et npm en cache), smoke test 4/4 | [26-local-1](captures/firas/26-local-1-actuelle.txt) |
| Même commande, 2e passage | idem | code 0, 69 s : ports « tenus par ce même environnement », « .env présent, non modifié » (empreinte et date comparées par le script de l'essai, identiques), smoke test 4/4 ; `mongo` reste « Running », mais **`api` et `web` sont recréés** (voir le constat ci-dessous) | [26-local-2](captures/firas/26-local-2-actuelle-relance.txt) |
| `actuelle --arret` | idem | code 0, 3 s : 3 conteneurs arrêtés et non retirés, 10 volumes `domiaffaire*` toujours là, ports 8080 et 4200 libres | [26-local-3](captures/firas/26-local-3-actuelle-arret.txt) |
| `v0` | idem | code 0, 49 s (toutes les étapes de build en cache) : `.env` non modifié, conteneurs du projet `domiaffaire` créés, route publique `/api/visitors/packs` en 200, page du client avec `<app-root>` | [26-local-4](captures/firas/26-local-4-v0.txt) |
| `v0 --arret` | idem | code 0, 8 s : 3 conteneurs arrêtés et non retirés, volumes toujours là, ports libres | [26-local-5](captures/firas/26-local-5-v0-arret.txt) |
| Essai par un tiers | Wassim, sur son PC (Windows 11, Compose 2.27.0-desktop.2, images DomiAffaire déjà présentes), commit `bb037a5`, le soir du 26/12/2026, terminal MSYS2 UCRT64 (bash 5.3.15) ; Firas a conseillé Git Bash, aucun passage à Git Bash n'est visible | clone fait ; `actuelle` (conteneurs démarrés à 21:08, sortie d'origine non gardée) ; compte CLIENT créé à 22:47:39 (nom et prénom non confirmés) ; `actuelle --arret` : « ok     : arrêté » ; `v0` (22:51), contrôlée par `mesure` : « v0 déjà lancée », packs 200, `<app-root>` ; `mesure` : premier lancement refusé (« SONAR_ADMIN_PASSWORD ne suit pas les règles de SonarQube »), relance acceptée et allée au bout (22:56 à 23:12) : « docs/mesures inchangé », puis **ÉCHEC** sur `ISO 5055 valeur retenue` | [fiche](iac/fiche-essai-tiers.md), [26-6](captures/firas/26-6-mesure.txt) (journal partiel) |
| Relances sur le PC de Wassim | **Claude Code, à la demande de Wassim**, de 23:29 à 23:30, avec le cache Docker du poste | `mesure --arret` code 0 ; `v0` code 0 (packs 200, `<app-root>`) ; `v0 --arret` code 0 ; `actuelle` code 0 (smoke test 4/4), le compte de 22:47:39 toujours en base ; connexion de Wassim à 23:32 (« Login successful ») | [26-7](captures/firas/26-7-arret.txt), [26-5](captures/firas/26-5-v0-relance.txt), [26-5 arrêt](captures/firas/26-5-v0-arret.txt), [26-4](captures/firas/26-4-actuelle-relance.txt) |

**Constat des essais : le second passage recrée `api` et `web`.** Dans l'essai local 2 et dans les runs 51988110646
et 52000138066 du workflow, `mongo` reste « Running », mais `api` et `web` sont « Recreate ». Les images sont les mêmes
(étapes en cache, mêmes empreintes de manifeste et de configuration). Seule change l'attestation de provenance que
BuildKit ajoute par défaut à chaque build ([documentation Docker](https://docs.docker.com/build/metadata/attestations/slsa-provenance/)).
Avec le magasin d'images containerd (Docker Desktop du poste ; non vérifié sur le runner), l'identifiant de l'image
change donc, et Compose recrée les deux conteneurs. Les données sont gardées (MongoDB n'est pas recréé, aucun volume
touché), et le contrôle du workflow (empreinte de `.env`, smoke test) passe. La phrase « `up -d` ne recrée que ce qui
a changé » de l'en-tête du script et de `infra/README.md` était fausse pour `api` et `web` : phrase corrigée (au second
passage, `api` et `web` peuvent être recréés ; MongoDB et les données sont gardés), comportement inchangé.

**L'écart de l'étape 6 (mesure) chez Wassim.** Les mesures sont allées au bout : « ok     : docs/mesures inchangé »,
puis « DIFFÉRENT  ISO 5055 valeur retenue », puis « ÉCHEC : au moins une mesure v0 n'est plus identique » (lignes de
sa première sortie). Les lignes « DIFFÉRENT » du journal sont `S4 npm audit` et `S4 Trivy`, qui sont permises, et `ISO 5055 valeur retenue`, qui ne l'est pas.
- API : 44 problèmes au lieu de 48 (Fiabilité 42 au lieu de 46) ; client identique (17).
- Absents : 4 `java:S3655` de `DomiAffaireServiceImpl.java` (lignes 366, 1468, 1483 et 1503). `java:S2259` (36),
  `java:S2589` (2) et le nombre de lignes de code (5 581) sont les mêmes.
- Seule la ligne 366 était déjà connue comme variable
  ([`iso5055-v0.md`](../mesures/v0/iso5055/iso5055-v0.md), [`partie-ines.md`](../control/partie-ines.md) §2.2) ; les
  3 autres sont nouvelles. **La cause n'est pas prouvée.**
- Vérifié par Claude, sans Docker : `bilan_mesures`, lancée sur ce journal, rend « ÉCHEC » (code 1) et ne liste que
  cette ligne.

**Décision de Firas : garder l'échec.** Ni `docs/mesures/v0`, ni `bilan_mesures`, ni la liste des écarts permis ne
changent : accepter cet écart cacherait une variation qu'on ne sait pas expliquer. **Limite :** cette valeur ISO 5055,
hors contrat qualité, n'est pas parfaitement reproductible d'une analyse à l'autre. **Suite :** refaire plusieurs
analyses du même code (`v0-baseline`) et comparer les lignes `java:S3655` trouvées.

**Non vérifié à ce jour** (aucun résultat noté dans le dépôt) :
- `staging` lancé par le script, ni en local ni dans le workflow ; `mesure` lancée par le script seulement chez
  Wassim (en échec), jamais en local par Claude ni dans le workflow ;
- l'essai du tiers : sortie d'origine de l'étape 2 (smoke test) non gardée ; relance de l'étape 4 et étape 7 faites
  par Claude Code ; nom et prénom du profil non confirmés ; questions posées non transmises ;
- `v0` sur un runner : le job v0 du workflow n'a jamais été lancé à la main ;
- un premier lancement sans cache Docker (poste vierge) : les essais locaux ont réutilisé le cache du poste ;
- ShellCheck : non installé sur le poste, non lancé.

**Limites.**
- **Critère non atteint :** l'étape 6 (mesure) est en échec, les questions posées ne sont pas transmises, et la
  relance de l'étape 4 et l'étape 7 ont été faites par Claude Code, pas par le tiers.
- Le PC de Wassim n'était pas vierge : des images DomiAffaire étaient déjà là (8, 18 et 26 décembre).
- Wassim connaissait déjà l'environnement Docker de v0 : même réussi, l'essai ne prouverait pas que le guide suffit à
  quelqu'un qui découvre l'environnement.
- Aide reçue : Firas a conseillé à Wassim d'utiliser Git Bash (que le guide demande déjà) et de passer à l'étape 2.
  Aucun passage à Git Bash n'est visible : toutes ses commandes, `actuelle --arret` et `mesure` comprises, ont tourné
  dans MSYS2 UCRT64 (bash 5.3.15). Le terminal n'est donc pas un blocage prouvé.
- Les 4 environnements utilisent les ports 8080 et 4200 : un seul à la fois.
- Le pipeline ne reconstruit à chaque PR que la version actuelle. v0 demande un lancement manuel, et la mesure
  (SonarQube et toutes les analyses ; `analyse-wassim.sh` seul a duré 3088 s à l'essai 7b de l'action 15) n'est
  jamais lancée par le pipeline.
- L'IaC décrit des environnements Docker sur un poste (`compose` et un script bash) : aucun serveur ni aucune machine
  virtuelle n'est créé, donc pas d'outil comme Terraform ou Ansible.
- Les durées du README viennent des essais de l'action 15. Les essais locaux du script (343 s pour `actuelle`, 49 s
  pour `v0`) ont réutilisé le cache Docker du poste : ils ne mesurent pas un premier lancement.
