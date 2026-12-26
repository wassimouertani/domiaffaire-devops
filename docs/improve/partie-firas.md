# Phase Improve : partie de Firas Chabouh (actions 2, 4, 5, 8, 15, 23, 26)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`) et part d'un défaut mesuré en phase 2 (`docs/mesures/v0/partie-firas.md`). Pour
chaque action : le défaut, ce qui a été fait côté Qualité (Dr. Ben Abdallah) et côté DevOps (Dr. Kachroudi), et la
preuve dans le dépôt. Une action = une branche `feature/*` = une PR vers `develop`, relue et commentée par un autre
membre.

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche |
|---|---|---|---|---|
| 4 Journalisation de l'API | M3 : 5 `System.out` (S106) + 2 `printStackTrace` (S4507) ; 24 lignes au `grep` du contrat | Journalisation utilisée seulement par endroits (2.3) | 0 et 0, bloquant dans le pipeline ; 0 ligne au `grep` ; erreur 500 journalisée | `feature/4-journalisation-api` |
| 23 Méthodes trop complexes | M3 : complexité cognitive > 15 (S3776) : API 1 (`checkDeadlines`, 18), client 1 (`auth.service.ts handleError`, 17) | Une méthode fait tout (conditions imbriquées, code recopié par mode de paiement) | 0 et 0, bloquant dans le pipeline ; comportement inchangé (tests) | `feature/23-complexite-cognitive` |
| 8 Build de production | Famille web : `ng build --configuration production` en échec, 3 budgets de style de composant dépassés (87,74 / 49,20 / 47,15 kB pour 4 kB) | Grosses feuilles importées dans des CSS de composant, recopiées dans chaque composant | Build réussi, 0 erreur de budget, budgets inchangés, bloquant dans le pipeline ; comparaison visuelle à terminer | `feature/8-build-production` |
| 2 `any` dans la CI | M4 : 405 `any` dans le client (typescript-eslint `no-explicit-any`, et `grep` du contrat) | Aucune règle de typage automatique (2.1) | `any` et `console` interdits sur toute ligne ajoutée ou modifiée, bloquant dans le pipeline ; total du client publié pour information | `feature/2-eslint-ci` |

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

**Affichage : ce qui a été comparé, et ce qui reste à faire.**
- Contrôle fait par une IA, sur une solution équivalente (Gantt et thème en styles globaux, `meta.load-css` sous
  `.theme-accueil`, tous les `@import` retirés des 3 CSS de composant), dans Chrome sans interface, **sans API ni
  internet** : styles calculés identiques sur l'accueil et `/faq` (1440 et 390 px de large) et sur `/login` (1440 px).
  Seul écart : l'`overflow` des images du carrousel, sans effet visible. Ce contrôle ne couvre pas les feuilles
  distantes (polices, Font Awesome) ni la règle `overflow: revert`, ajoutée ensuite.
- **La comparaison visuelle des pages client, admin et Gantt reste à faire** (captures avant/après de Firas : accueil,
  `/client/all-blogs`, `/admin`, `/admin/deadlines`, réseau de l'accueil). L'état « avant » est le commit `b4cca69`.
- Différence attendue et acceptée : la police Roboto, bloquée en v0, se charge maintenant. Toute autre différence
  sera traitée comme une régression.

**Limites.**
- Les 76 `@keyframes` du thème sont maintenant globaux. Noms en double vérifiés par une IA : `flash`
  (`my-domiciliation-requests`) reste préfixé par Angular, et `pulse` (Dropzone) n'est utilisé par aucune page :
  aucun effet.
- Spécificité : l'encapsulation d'Angular ajoutait un attribut à chaque partie d'un sélecteur ; `.theme-accueil`
  n'ajoute qu'une classe. L'ordre des règles du thème entre elles peut donc changer dans de rares cas ; le contrôle
  ci-dessus n'a trouvé aucun écart sur l'accueil.
- Le JavaScript de Bootstrap 4.5.2 (`bootstrap.min.js`) est toujours chargé par `home.component.ts` et
  `footer.component.ts`, comme en v0 : hors du sujet de cette action (build et styles).
- Le Dockerfile du client (`docker/v0/web`) n'est pas modifié ici : il sert aussi à v0, dont le build de production
  échoue. Le build de production dans l'image est traité à l'action 15.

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

**Captures à faire par Firas** (`docs/improve/captures/firas/`) : `02-1-pr-eslint-vert.png` (résumé du run de la
PR #65), `02-2-demo-any-rouge.png` (résumé du run de la PR #66), `02-3-demo-any-journal.png` (journal de l'étape
ESLint de la PR #66).

**Limites.**
- Une ligne déplacée ou réindentée compte comme modifiée : un `any` ancien sur cette ligne est alors signalé. C'est
  voulu (la ligne est réécrite, elle doit être typée), et c'est aussi le comportement de SonarQube.
- Un `any` retiré n'est pas compté : seul le total, publié pour information, montre la baisse.
- Le contrôle porte sur les fichiers `.ts` de `src` (comme la mesure v0), pas sur les gabarits HTML.
