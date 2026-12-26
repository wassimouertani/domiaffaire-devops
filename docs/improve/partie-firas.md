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
