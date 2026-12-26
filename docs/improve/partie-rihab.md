# Phase Improve : partie de Rihab Gharbi (actions 1, 6, 7, 13, 18, 20, 22, 27)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`, section 7) et part d'un défaut mesuré en phase 2. Pour chaque action : le défaut,
ce qui a été fait côté DevOps et côté Qualité, et la preuve dans le dépôt. Une action = une branche = une PR vers
`develop`, relue et approuvée par un autre membre. Deux actions liées partagent une branche quand l'une ne peut pas
être faite sans l'autre (20 et 1, 7 et 6, 18 et 27).

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche et PR |
|---|---|---|---|---|
| 20 Gestion des erreurs | 133 `try/catch` dans les contrôleurs ; S2147 : 21 | Pas de traitement d'erreur commun | 0 `try/catch` ; S2147 : 0 | `feature/20-1-gestion-erreurs`, #40 |
| 1 Typage des réponses | 130 `ResponseEntity<?>` | Aucune règle de typage | 0 | `feature/20-1-gestion-erreurs`, #40 |
| 7 Classe « fourre-tout » | S1200 : 4 classes ; S104 : 1 fichier ; CBO max 78 | Service unique (H5) | S1200 : 0 ; S104 : 0 | `feature/7-6-decoupage-service`, #41 |
| 6 Code copié | duplication API 8,8 %, client 10,0 % | Pas de revue ni d'analyse | ≤ 3 % sur le nouveau code, bloquant | `feature/7-6-decoupage-service`, #41 |
| 18 Quality Gate du contrat | aucun seuil appliqué | Aucun seuil (H13) | 1 pipeline vert + 1 pipeline rouge provoqué | `feature/18-27-quality-gate-contrat`, #42 (puis #46, #48, #50) |
| 27 Seuils déjà atteints | DIT > 7 : 0 ; cyclomatique > 20 : 0 ; dette : A | Aucune protection | conditions bloquantes, aucune régression | `feature/18-27-quality-gate-contrat`, #42 |
| 22 Commandes sans effet | Print, Filters, Search sans effet sur 4 pages | Aucune méthode Angular derrière | défaut non reproductible | `feature/22-consultations`, #44 (puis #52) |
| 13 Workflow Git | 0 PR, aucune revue | Pas de revue (H1, H4) | 46 PR fusionnées ; 0 push direct | `docs/13-workflow-git`, #45 |

## Actions 20 et 1 : gestionnaire d'erreurs commun et réponses typées

**Défaut.** À v0, chaque méthode des contrôleurs traduisait elle-même les exceptions : 133 blocs `try/catch` recopiés
(46 `try` et 56 `catch` dans `AdminController` seul), dont 21 `catch` identiques (java:S2147). Pour pouvoir renvoyer
soit une donnée, soit un message d'erreur, les méthodes étaient déclarées `ResponseEntity<?>` (130 fois) : le type de
la réponse n'était plus vérifié par le compilateur.

**Qualité (Maintenabilité, Fiabilité).**
- Un seul composant, `advice/ApplicationExceptionHandler` (`@RestControllerAdvice`), traduit chaque exception en code
  HTTP : 404 pour les ressources absentes, 400 pour une requête invalide, 401 pour une authentification refusée, 403
  pour l'accès à la ressource d'un autre utilisateur, 204 pour une liste vide, 500 pour une erreur de fichier.
- Le format de réponse reste celui de v0, `{"message": …}` : le client web n'a pas été modifié.
- Trois exceptions métier remplacent les retours d'erreur écrits à la main : `RequeteInvalideException`,
  `AuthentificationRefuseeException`, `AccesRefuseException`.
- Chaque méthode déclare son vrai type de retour (`ResponseEntity<UserDTO>`, `ResponseEntity<List<PackDTO>>`, …).
- `ApplicationExceptionHandlerTest` vérifie le code et le message de chaque cas.

**DevOps.** Le pipeline rejoue ces tests à chaque PR ; le Quality Gate refuse tout nouveau problème de
maintenabilité ISO 5055.

**Résultat.** Contrôleurs : 133 → **0** `try/catch`, S2147 21 → **0**, 130 → **0** `ResponseEntity<?>`.

## Actions 7 et 6 : découpage de `DomiAffaireServiceImpl` et duplication

**Défaut.** `DomiAffaireServiceImpl` (1 585 lignes) portait presque toute la logique métier : elle dépendait de 65
classes (S1200 ; CBO 78 selon CK) et était le seul fichier S104. Avec `Mapper` (31), `AdminController` (30) et
`ReservationServiceImpl` (26), elle faisait partie des 4 classes S1200 de M1. Le découpage traite les quatre :
services par domaine, mappers séparés, contrôleurs découpés, `ReservationServiceImpl` réduit.

**Qualité (Modularité, Analysabilité).**
- Le service est remplacé par 14 services d'un seul domaine chacun : `CompteService`, `DocumentService`,
  `ConsultationService`, `ChatService`, `DomiciliationService`, `ReponseAdminService`, `ContratService`, `PackService`,
  `FaqService`, `BlogCategorieService`, `BlogService`, `BlogUtilisateurService`, `SalleService`, `ExportCsvService`.
- Les mappers sont séparés de la même façon (`ContenuMapper`, `DomiciliationMapper`, `ReservationMapper`).
- Les gros contrôleurs sont découpés par domaine (18 contrôleurs). Les routes ne changent pas : 143 avant, 143 après.
- Les 19 exceptions du projet héritent d'un parent commun, `ExceptionMetier` : un contrôleur déclare
  `throws ExceptionMetier` au lieu de dépendre de chaque exception, ce qui baisse son couplage.
- Action 6 : le code recopié est factorisé pendant le découpage : aide `Fichiers` (lecture et contrôle des images et
  documents), `UtilisateurConnecte` (utilisateur courant), `mettreAJourProfil` (mise à jour d'un profil, commune aux
  trois rôles).
- Tests unitaires des nouveaux services : `CompteServiceTest`, `ContratServiceTest`, `CatalogueEtConsultationTest`,
  `DomiciliationEtDiscussionTest`.

**DevOps.** Depuis l'action 18, java:S1200 et java:S104 font partie des règles bloquantes du pipeline (0 occurrence
autorisée), et la duplication du nouveau code est une condition du Quality Gate (seuil 3 %).

**Résultat.** S1200 4 → **0**, S104 1 → **0** sur `develop`. Duplication : la condition est respectée par chaque PR
fusionnée depuis #42, et la PR de démonstration #47 montre qu'elle bloque (8,55 % puis 65 %, au-dessus de 3 %).

## Actions 18 et 27 : Quality Gate avec les seuils du contrat

**DevOps (Infrastructure as Code).**
- `qualite/quality-gate.json` contient les conditions du contrat (§5.1), pas celles par défaut de SonarQube :
  - note de sécurité du nouveau code A ;
  - couverture du nouveau code ≥ 80 % (API) ;
  - duplication du nouveau code ≤ 3 % ;
  - note de maintenabilité (ratio de dette) A.
- Le même fichier liste les règles du contrat avec 0 occurrence autorisée : java:S1200, java:S104, java:S1541 pour
  l'API, typescript:S104, typescript:S1541 pour le client. `scripts/sonar_ci.py regles` les vérifie après chaque
  analyse.
- `scripts/heritage.py` calcule la profondeur d'héritage (DIT, définition CK) de chaque classe de l'API ; au-dessus de
  7, le pipeline échoue.
- Le résumé du pipeline (`scripts/sonar_ci.py statut`, #48) affiche chaque condition (respectée ou en échec) et les
  chiffres du nouveau code : lignes, lignes à couvrir, couverture, lignes dupliquées.
- `scripts/ci-base.sh` (#50) date la base de comparaison au vrai départ de la PR. Avant, quand une PR récupérait
  `develop`, son nouveau code tombait à 0 ligne et le Quality Gate passait au vert sans rien vérifier.

**Qualité (Testabilité).** Pour respecter la couverture du nouveau code, `RoutesControleursTest` (#46) appelle les 143
routes avec MockMvc et vérifie qu'aucune ne répond 5xx et que chacune appelle son service. Couverture de l'API : 67,3 %
→ **78,5 %**, paquet `services` : **89,6 %**.

**Action 27.** Les seuils déjà atteints à v0 deviennent bloquants pour ne pas régresser : DIT ≤ 7 (v0 max 3, maintenant
4 avec `ExceptionMetier`), complexité cyclomatique ≤ 20 (S1541 : 0), ratio de dette A.

**Pipeline rouge provoqué.** La PR #47 (`demo/quality-gate-rouge`, fermée sans fusion) copie un service sans tests.
Le Quality Gate est rouge sur deux seuils : duplication 8,55 % (> 3 %) et couverture du nouveau code 51,6 % (< 80 %).
Le job SonarQube échoue, la publication n'est pas lancée et la fusion est bloquée.

## Action 22 : Print, Filters et Search dans la liste des consultations

**Défaut.** Dans les 4 pages de consultations du comptable (Inbox, Accepted, Rejected, History), les commandes Print,
Filters et Search étaient affichées mais aucune méthode Angular n'était derrière.

**Qualité (Adéquation fonctionnelle).** Correction sans fonction nouvelle, comme décidé au questionnaire :
- un composant commun, dans `consultation-validation/outils/`, porte Search et Print (`window.print()`) ;
- un composant porte le menu Filters (All, None, Accepted, Rejected, Validated) ;
- un pipe, `filtreConsultations`, filtre la liste déjà affichée ;
- les 4 pages utilisent les mêmes composants : le code n'est pas recopié 4 fois.

En testant, la page Accepted plantait (« dateTimeArray is not iterable ») sur une consultation sans date proposée,
défaut présent à v0. Corrigé dans #52 avec le même contrôle que les 3 autres pages.

**DevOps.** Le build Angular et l'analyse SonarQube du client passent dans le pipeline (#44, #52).

**Résultat.** Search, Filters et Print fonctionnent sur les 4 pages ; le défaut n'est plus reproductible.

## Action 13 : workflow Git et revue de code

**DevOps.**
- Branches `main` / `develop` / `feature/*` (ou `fix/`, `docs/`, `test/`, `ci/`), commits `feat:`, `fix:`,
  `refactor:`, `test:`, `ci:`, `docs:`, `chore:` (`docs/convention-de-travail.md`).
- `develop` : PR obligatoire, 1 approbation d'un membre autre que le dernier à avoir poussé, 8 jobs du pipeline
  obligatoires.
- `main` : ruleset GitHub avec 4 règles : PR obligatoire (`pull_request`), checks obligatoires
  (`required_status_checks`), push forcé interdit (`non_fast_forward`), suppression interdite (`deletion`).

**Qualité.** La vérification est écrite dans `docs/convention-de-travail.md` §6.

**Résultat (14/12/2026).**

| Mesure | Valeur | Cible |
|---|---|---|
| PR fusionnées dans `develop` | **46** | ≥ 4 PR relues |
| Commits arrivés sur `develop` sans PR | **0** (hors import initial) | 0 |
| Commits sur `main` depuis l'import initial | **0** | 0 push direct |

## Preuves

Captures dans `docs/improve/captures/rihab/` :

| Capture | Ce qu'elle montre | Source |
|---|---|---|
| `20-1-pipeline-vert-pr40.png` | 8 checks verts et obligatoires, fusion bloquée tant qu'il n'y a pas d'approbation | PR #40 |
| `07-6-pipeline-vert-pr41.png` | 8 checks verts après le découpage | PR #41 |
| `07-27-sonarqube-regles-heritage.png` | S1200, S104, S1541 : 0 ; DIT max 4 ; ISO 5055 +0 ; Quality Gate OK | résumé du pipeline sur `develop` |
| `18-1-pipeline-vert-pr42.png` | 8 checks verts avec le Quality Gate du contrat | PR #42 |
| `18-2-couverture-avant-tests-controleurs.png` | API 67,3 %, `services` 88,8 % | résumé JaCoCo sur `develop` |
| `18-3-couverture-tests-controleurs.png` | API 78,5 %, `services` 89,6 % | résumé JaCoCo, PR #46 |
| `18-4-quality-gate-vert.png` | Quality Gate OK, règles du contrat respectées | résumé SonarQube, PR #46 |
| `18-5-pipeline-rouge.png` | analyse SonarQube API en échec, publication non lancée, fusion bloquée | PR #47 (fermée sans fusion) |
| `18-6-quality-gate-rouge-duplication.png` | duplication du nouveau code 65 % > 3 % | résumé SonarQube, PR #47 |
| `18-7-quality-gate-rouge-deux-seuils.png` | couverture 51,6 % < 80 % et duplication 8,55 % > 3 % | résumé SonarQube, PR #47 après #50 |
| `22-0-pipeline-vert-pr44.png` | 8 checks verts | PR #44 |
| `22-1-inbox-liste.png` à `22-6-print.png` | Inbox : liste, Search, menu Filters, filtres Accepted et Rejected, Print | application sur `develop` |
| `22-7-accepted-erreur-date.png` | défaut v0 : page Accepted en erreur | application avant #52 |
| `22-8-rejected-filtre.png` à `22-10-history-filtre-rejected.png` | filtres sur Rejected et History | application sur `develop` |
| `22-11-accepted-corrige.png`, `22-12-accepted-search-bilan.png` | page Accepted corrigée, Search | application après #52 |
| `13-protection-main.png` | `main` protégée (4 règles), aucun commit direct | `gh api` et `git log`, 14/12/2026 |
