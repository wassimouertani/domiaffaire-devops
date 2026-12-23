# Phase Improve : partie de Firas Chabouh (actions 2, 4, 5, 8, 15, 23, 26)

Cette page sert au chapitre Improve du rapport. Chaque action vient du plan d'action de l'Analyze
(`docs/analyze/chapitre-analyze.md`) et part d'un défaut mesuré en phase 2 (`docs/mesures/v0/partie-firas.md`). Pour
chaque action : le défaut, ce qui a été fait côté Qualité (Dr. Ben Abdallah) et côté DevOps (Dr. Kachroudi), et la
preuve dans le dépôt. Une action = une branche `feature/*` = une PR vers `develop`, relue et commentée par un autre
membre.

| Action | Défaut mesuré (v0) | Cause | Résultat | Branche |
|---|---|---|---|---|
| 4 Journalisation de l'API | M3 : 5 `System.out` (S106) + 2 `printStackTrace` (S4507) ; 24 lignes au `grep` du contrat | Journalisation utilisée seulement par endroits (2.3) | 0 et 0, bloquant dans le pipeline ; 0 ligne au `grep` ; erreur 500 journalisée | `feature/4-journalisation-api` |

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

Les deux captures sont des extraits du journal du pipeline de la PR #62 (run GitHub Actions `51332609143`, commit
`e7466de`), lus avec `gh run view 51332609143 --log` et mis en page sans changer le texte des lignes.

- `docs/improve/captures/firas/04-1-regles-s106-s4507.png` : job « Analyse : SonarQube API + ISO 5055 (Quality Gate
  bloquant) », tableau « Règle / Ouverts / Max » avec `java:S106 0 0` et `java:S4507 0 0`, puis « Règles du contrat :
  tous les seuils sont respectés ».
- `docs/improve/captures/firas/04-2-test-journalisation.png` : job « Tests : unitaires (Surefire) », test
  `fichierIllisibleRenvoie500EtJournaliseLaCause` : la ligne `ERROR … ApplicationExceptionHandler` avec l'exception
  d'origine, puis 10 tests sur 10 réussis dans la classe et 212 sur 212 dans le job (lignes `INFO` du démarrage de
  MockMvc retirées de l'extrait).
