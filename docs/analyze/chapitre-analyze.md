# Chapitre Analyze : remonter aux causes

Travail d'équipe (note de groupe) : Ines Cherif, Firas Chabouh, Rihab Gharbi, Wassim Ouertani.

**Données.** Les mesures de la phase Measure sur `v0-baseline` (`docs/mesures/v0/`) et un entretien avec le
développeur initial de l'application.

**Trois natures de preuve, toujours séparées dans ce chapitre :**

| Marque | Nature | Valeur |
|---|---|---|
| **[M]** | Fait technique mesuré (outil, test, rapport de la phase Measure) | Établi, rejouable |
| **[E]** | Témoignage du développeur initial (entretien) | Fait déclaré, non vérifiable dans le dépôt |
| **[H]** | Lien de cause à effet supposé par l'équipe | Hypothèse : plausible, non confirmée par une mesure |

Un fait [M] ou [E] peut être sûr alors que son lien avec le défaut reste [H] : dans les diagrammes d'Ishikawa, la
colonne « lien avec l'effet » dit lequel des deux cas s'applique.

**Fichiers de ce dossier** (tous recalculés par `python scripts/pareto_v0.py`, qui lit seulement
`docs/mesures/v0/`) :

| Fichier | Contenu |
|---|---|
| `pareto-v0.csv`, `pareto-v0.svg` | Pareto par motif |
| `pareto-v0-regles.csv` | Détail : chaque règle ou source, son motif, constats agrégés, défauts uniques, score |
| `points-chauds-v0.csv` | Les 15 fichiers les plus mal notés |

---

## 1. Prioriser : le Pareto des défauts

### 1.1 Méthode

**Constats agrégés et défauts uniques.** Les outils ne comptent pas tous de la même façon :

| Source | Constats agrégés (lignes des rapports) | Défauts uniques | Règle de dédoublonnage |
|---|---|---|---|
| Trivy (API) | 99 | 94 | une CVE = 1 défaut, même si elle touche 2 paquets (5 cas) |
| `npm audit` (client) | 290 | 261 | une alerte GHSA = 1 défaut, même si plusieurs paquets la remontent |
| Blocs dupliqués (SonarQube) | 362 | **au plus 181** | SonarQube compte un bloc dans chaque fichier d'une duplication : une duplication = au moins 2 blocs. Le nombre exact de duplications distinctes n'est pas dans les exports ; on prend la borne haute (blocs / 2) |
| Issues SonarQube | 858 | 858 | une issue = 1 défaut ; une issue à plusieurs impacts n'est comptée qu'une fois |
| ESLint, tests S1 / S2, Gitleaks | 557 + 17 + 1 | identiques | une ligne = un endroit du code, un cas de test (le cas 4 de S1 couvre 5 routes et compte pour 1) ou un secret |
| **Total** | **2 184** | **1 969** | |

**Ce qui n'est pas compté deux fois :**
- les tests HTTP S3 rejouent le secret déjà trouvé par Gitleaks ;
- S4 « CVSS ≥ 9 » est un sous-ensemble des résultats Trivy et `npm audit` ;
- ISO 5055 regroupe des issues SonarQube déjà comptées ;
- les règles CSS « sélecteur ou propriété en double » sont rangées dans « CSS invalide », pas dans la duplication.

ESLint (`no-console`, `no-explicit-any`) et SonarQube ne se recouvrent pas : l'analyse SonarQube du client ne
contient aucune issue sur `console` ni sur `any`.

**Gravité.** C'est le niveau donné par l'outil : bloquant ou critique 5, haute 4, moyenne 3, basse 2, info 1.
Quand l'outil ne donne pas de niveau, l'équipe a choisi une valeur et l'a écrite dans le script
(`GRAVITE_SANS_NIVEAU`) :
- route qui accepte à tort une lecture ou une modification (S1, S2) : 5 ;
- secret en dur : 5 ;
- `console.*` : 3, le niveau de `System.out` (java:S106) dans la même analyse ;
- `any` : 2 ;
- duplication : 3.

**Motif.** C'est une cause récurrente. Chaque règle est rangée dans un seul motif (table `MOTIFS` du script). Les
règles de style non rangées vont dans « Conventions et code mort ».

**Score.** Le score d'un motif est la somme des gravités de ses **défauts uniques**. **Les pourcentages du Pareto
sont des parts de ce score pondéré, pas des parts du nombre de défauts.** La dernière colonne du tableau donne la
part du nombre de défauts, pour comparer.

### 1.2 Résultat

![Pareto des défauts uniques v0](pareto-v0.svg)

| Rang | Motif | Constats agrégés | Défauts uniques | Score pondéré | Part du score | Cumul du score | Part du nombre de défauts |
|---|---|---|---|---|---|---|---|
| 1 | Typage faible (`any`, joker `<?>`) | 535 | 535 | 1 330 | 23,6 % | 23,6 % | 27,2 % |
| 2 | Dépendances obsolètes et vulnérables | 389 | 355 | 1 243 | 22,0 % | 45,6 % | 18,0 % |
| 3 | Conventions et code mort | 409 | 409 | 1 001 | 17,7 % | 63,4 % | 20,8 % |
| 4 | Erreurs mal gérées et traces de débogage | 227 | 227 | 658 | 11,7 % | 75,0 % | 11,5 % |
| 5 | Code copié (duplication) | 378 | ≤ 197 | ≤ 607 | 10,8 % | 85,8 % | 10,0 % |
| 6 | CSS invalide | 113 | 113 | 340 | 6,0 % | 91,8 % | 5,7 % |
| 7 | Accessibilité et HTML invalide | 103 | 103 | 329 | 5,8 % | 97,6 % | 5,2 % |
| 8 | Contrôle d'accès incomplet | 21 | 21 | 102 | 1,8 % | 99,5 % | 1,1 % |
| 9 | Classe ou méthode surdimensionnée | 8 | 8 | 26 | 0,5 % | 99,9 % | 0,4 % |
| 10 | Secret écrit en dur | 1 | 1 | 5 | 0,1 % | 100 % | 0,1 % |
| | **Total** | **2 184** | **1 969** | **5 641** | | | |

**Lecture.**
- 5 motifs sur 10 portent 80 % du score pondéré (le seuil est franchi au 5e).
- Le 3e, « Conventions et code mort », est un ensemble de petites règles de style **sans cause commune** : il n'a pas
  d'Ishikawa propre.
- Les **3 défauts dominants** retenus pour l'Ishikawa sont donc : **typage faible**, **dépendances vulnérables** et
  **erreurs mal gérées**. Ces dernières sont aussi en cause dans 2 des 3 défauts reproduits en Measure :
  - la page blanche du blog : l'erreur n'est écrite que dans la console ;
  - le message « An error occurred: true » à l'envoi de la demande de domiciliation.

**Le 20 / 80 au niveau des règles.** Avec 10 motifs, 5 motifs portent 80 % du score : c'est un 50 / 80, pas un
20 / 80. La règle des 20 / 80 se vérifie au niveau plus fin des règles (`pareto-v0-regles.csv`, trié par score
pondéré) :
- **13 règles sur 86 (15 %) portent 81,9 % du score** ;
- les 6 premières (7 % des règles) en portent déjà 63,3 % : `npm audit`, `no-explicit-any`, blocs dupliqués,
  `java:S1452` (`ResponseEntity<?>`), `no-console`, Trivy. Elles appartiennent toutes aux 3 défauts dominants ou à la
  duplication.

**Contrôle de sensibilité.** En comptant les défauts uniques sans gravité, les mêmes motifs restent dans les 5
premiers (typage, conventions, dépendances, erreurs, duplication), seul l'ordre change. Les poids ne décident donc
pas à eux seuls des défauts dominants.

### 1.3 Ce que le Pareto ne dit pas

- **Peu de défauts ne veut pas dire peu grave.** Le contrôle d'accès (21 défauts) et le secret en dur (1) sont en
  bas du classement. Pourtant, un seul de ces défauts permet de lire ou de modifier les données d'un autre
  utilisateur. Ils restent dans le plan d'action : ce sont des seuils du contrat (S1, S2, S3).
- **La classe surdimensionnée a peu de règles qui la signalent** (8 défauts). Elle apparaît surtout dans les points
  chauds (section 3) et dans les métriques CK.
- **La duplication est une borne haute.** Son nombre réel de duplications distinctes peut être plus bas, donc son
  rang aussi. Il ne peut pas être plus haut. Le motif compte 197 défauts : au plus 181 duplications (blocs / 2) et
  16 chaînes de caractères répétées (`java:S1192`).
- **Environ 15 % des constats** viennent de fichiers de `src/assets/` (thème et scripts de la page d'accueil). Ils
  sont comptés, mais traités à part dans le plan d'action.
- **Deux analyses SonarQube différentes** sont utilisées : l'export complet des issues ne contient pas la règle S104,
  qui est prise dans l'export M1 de l'analyse de référence.
- **ISO/IEC 5055 n'est pas une source de plus dans le Pareto.** Ses occurrences sont des issues SonarQube
  (`docs/mesures/v0/iso5055/iso5055-v0.md`), rangées dans les motifs comme les autres issues :
  - Fiabilité API : 46 (CWE-476, valeur nulle possible : `java:S2259` ×36, `java:S3655` ×10), motif « Erreurs mal
    gérées ». Le Pareto en compte 45 (36 + 9) : l'export complet des issues est antérieur au rejeu sur poste vierge,
    qui a trouvé un `java:S3655` de plus ;
  - Sécurité client : 2 CWE-79 (`typescript:S6268`, les 2 `bypassSecurityTrustHtml`), motif « Contrôle d'accès
    incomplet », et 15 CWE-477 (`typescript:S1874`, API dépréciée), motif « Conventions et code mort » ;
  - Sécurité et Maintenabilité API : les 2 mêmes issues CWE-571 (`java:S2589`, condition toujours vraie), motif
    « Conventions et code mort ».

  **Écart vérifié sur CWE-477 :** l'export complet des issues du client (`securite/sonarqube/web-issues-toutes.json`)
  ne contient que 4 `typescript:S1874`, contre 15 dans l'analyse ISO 5055. Les deux exports ne viennent pas de la
  même analyse : 386 issues ouvertes dans l'export du Pareto, 413 dans l'analyse ISO 5055. La règle S1874 a besoin
  des types d'Angular, donc de `node_modules` installé avant l'analyse (correctif de `preparer-sonarqube.sh`) :
  l'analyse de l'export a très probablement été faite sans eux. Les 11 issues manquantes (gravité 2) ajouteraient 22 points au motif
  « Conventions et code mort » (1 001 → 1 023) : aucun rang ne change. Le Pareto v1 sera calculé sur une analyse
  faite avec `node_modules`, comme l'analyse ISO 5055.

  Le seuil du contrat (0 nouvelle occurrence en Maintenabilité et en Sécurité) devient l'action 19 du plan.

---

## 2. Remonter : diagrammes d'Ishikawa des 3 défauts dominants

Méthode des 6M vue en cours. Dans les diagrammes, chaque cause porte sa nature de preuve ([M], [E]). Sous chaque
diagramme, un tableau dit si le **lien** entre la cause et le défaut est montré par une mesure ou reste une
hypothèse [H].

### 2.1 Défaut 1 : typage faible

**Effet [M] :**
- client : 405 `any` (ESLint) ;
- API : 130 `ResponseEntity<?>` (java:S1452), tous dans les contrôleurs (AdminController 55, AccountantController
  29, ClientController 28, UserController 12, autres 6).

```mermaid
flowchart LR
    MO["<b>Main d'œuvre</b><br/>Spring Boot et Angular appris quelques jours<br/>avant le développement [E]"] --> E
    ME["<b>Méthode</b><br/>Copier-coller pour aller vite sur des fonctions proches [E]<br/>Développeur seul, une seule branche,<br/>aucune revue de code : 1 commit, 0 PR [E] [M]"] --> E
    MA["<b>Machine</b><br/>tsconfig strict, mais any explicite permis [M]<br/>Aucun linter dans le projet [M]"] --> E
    MT["<b>Matière</b><br/>ResponseEntity&lt;?&gt; dans tous les contrôleurs [M]"] --> E
    MS["<b>Mesure</b><br/>Aucune règle sur any ni sur les types joker avant ce projet [M]"] --> E
    MI["<b>Milieu</b><br/>Priorité aux fonctionnalités, pas à la qualité interne [E]"] --> E
    E(["<b>TYPAGE FAIBLE</b><br/>405 any · 130 ResponseEntity&lt;?&gt;"])
```

| Cause | Nature du fait | Lien avec l'effet |
|---|---|---|
| Aucun linter, `any` explicite permis par le `tsconfig` | [M] | **Montré** : aucun outil ne pouvait signaler les 405 `any` |
| Aucune règle de typage avant ce projet | [M] | **Montré** : rien n'interdisait ces types |
| Le même `ResponseEntity<?>` dans les 4 contrôleurs | [M] | [H] : la répétition fait penser à un modèle recopié, mais la copie elle-même n'est pas prouvée |
| Développeur seul, sans revue de code (1 commit, 0 PR) | [E] [M] | [H] : un relecteur aurait pu refuser les `any`, ce n'est pas prouvé |
| Frameworks appris juste avant le développement | [E] | [H] |
| Priorité aux fonctionnalités | [E] | [H] |

**Cause racine retenue :** **aucune règle de typage appliquée automatiquement** : pas de linter, pas de pipeline,
pas de Quality Gate. C'est le seul lien montré par les mesures.

### 2.2 Défaut 2 : dépendances obsolètes et vulnérables

**Effet [M] :**
- API : 94 CVE (Trivy, 12 constats critiques) ;
- client : 261 alertes (`npm audit`, 13 critiques) ;
- **22 vulnérabilités CVSS ≥ 9 dont le correctif public est sorti depuis plus d'un mois** (seuil du contrat : 0) ;
- 360 vulnérabilités sans délai de correction écrit (compte de S4 : 99 constats Trivy + 261 alertes `npm audit` ; le
  Pareto, lui, compte 94 CVE uniques côté API).

```mermaid
flowchart LR
    MO["<b>Main d'œuvre</b><br/>Aucune mise à jour depuis la livraison :<br/>Spring Boot 3.1.10, Angular 15.2 [M]"] --> E
    ME["<b>Méthode</b><br/>Aucun délai de correction écrit :<br/>360 vulnérabilités sans délai [M]<br/>Développeur seul, aucune revue : personne d'autre<br/>ne suivait les versions [E] [M]"] --> E
    MA["<b>Machine</b><br/>Aucun scan automatique des dépendances [M]"] --> E
    MT["<b>Matière</b><br/>Spring Boot 3.1.10 apporte Tomcat 10.1.19 et Spring 6.0 [M]<br/>Deux versions de jjwt (0.9.1 et 0.11.5) [M]<br/>Client : 11 paquets critiques, tous indirects [M]"] --> E
    MS["<b>Mesure</b><br/>Aucune mesure de sécurité des dépendances avant ce projet [M]"] --> E
    MI["<b>Milieu</b><br/>Projet de fin d'études arrêté après la soutenance (2024) [E]<br/>Correctifs sortis entre 2023 et 2026 [M]"] --> E
    E(["<b>DÉPENDANCES VULNÉRABLES</b><br/>22 CVSS ≥ 9 corrigeables<br/>360 sans délai écrit"])
```

| Cause | Nature du fait | Lien avec l'effet |
|---|---|---|
| Versions figées (Spring Boot 3.1.10) | [M] | **Montré** : les 18 CVSS ≥ 9 de l'API sont dans des composants apportés par cette version |
| Correctifs publiés après la livraison | [M] | **Montré** : dates de sortie des correctifs (`s4-cvss9-v0.csv`) |
| Aucun scan, aucun délai écrit | [M] | **Montré** : rien ne pouvait signaler ces 355 défauts |
| Projet arrêté après la soutenance | [E] | [H] : explique pourquoi personne n'a mis à jour, mais n'est pas mesurable |
| Développeur seul, sans revue de code | [E] [M] | [H] : une seule personne pour coder et suivre les versions |

**Cause racine retenue :** **aucune surveillance automatique des dépendances** dans un projet qui n'a plus été mis
à jour après sa livraison.

### 2.3 Défaut 3 : erreurs mal gérées et traces de débogage

**Effet [M] :**
- client : 152 `console.*` ;
- API : 5 `System.out` et 2 `printStackTrace` ;
- API : 45 déréférencements possibles de valeur nulle dans l'export complet des issues (java:S2259 36, java:S3655 9),
  46 au rejeu sur poste vierge (un java:S3655 de plus ; ISO 5055 Fiabilité, CWE-476) ;
- API : 21 `catch` identiques à fusionner (java:S2147) ;
- 2 défauts reproduits : la page blanche du blog (erreurs seulement dans la console) et le message
  « An error occurred: true » à l'envoi de la demande de domiciliation.

```mermaid
flowchart LR
    MO["<b>Main d'œuvre</b><br/>System.out, printStackTrace et try/catch :<br/>pratiques apprises à l'époque [E]"] --> E
    ME["<b>Méthode</b><br/>Vérification à la main (Postman, navigateur) [E]<br/>Aucune revue de code : 1 commit, 0 PR [E] [M]<br/>Traduction des exceptions dans chaque contrôleur :<br/>AdminController 46 try / 56 catch [M]"] --> E
    MA["<b>Machine</b><br/>Aucun outil d'analyse statique [E] [M]<br/>Logger Slf4j présent dans 4 classes seulement [M]"] --> E
    MT["<b>Matière</b><br/>Composants Angular sans affichage d'erreur :<br/>page blanche du blog [M]"] --> E
    MS["<b>Mesure</b><br/>0 test automatisé [M]"] --> E
    MI["<b>Milieu</b><br/>Défauts connus laissés pour tenir la date [E]"] --> E
    E(["<b>ERREURS MAL GÉRÉES</b><br/>152 console.* · 7 System.out / printStackTrace<br/>45 null possibles · 2 défauts reproduits"])
```

| Cause | Nature du fait | Lien avec l'effet |
|---|---|---|
| Erreur du blog écrite seulement dans la console, aucun message à l'écran | [M] | **Montré** : reproduit en Measure (`defauts/blog.md`) |
| Traduction des exceptions recopiée dans chaque contrôleur | [M] | **Montré** pour les `catch` en double (S2147 : 21) |
| 0 test automatisé | [M] | [H] : des tests auraient pu révéler ces cas d'erreur, ce n'est pas prouvé |
| `@Slf4j` dans 4 classes, `System.out` / `printStackTrace` ailleurs | [M] | **Montré** : la journalisation existe mais n'est pas appliquée partout |
| Pratiques apprises à l'époque | [E] | [H] |
| Défauts connus laissés pour tenir la date | [E] | [H] : on ne sait pas lesquels |

**Cause racine retenue :** **pas de traitement d'erreur commun**, une **journalisation utilisée seulement par
endroits** (`@Slf4j` dans 4 classes, `System.out` et `printStackTrace` ailleurs), et **aucun contrôle automatique**
pour signaler les traces de débogage.

### 2.4 Les hypothèses de départ face aux mesures

Avant la phase Measure, l'équipe avait noté 15 causes supposées (H1 à H15), pour savoir quoi mesurer. Ces notes de
travail ne sont pas un livrable de Define. Voici chacune face aux résultats :

| ID | Hypothèse | Verdict | Preuve |
|---|---|---|---|
| H1 | Développeur unique, aucune revue de code formelle | **Confirmée par l'entretien** ; non mesurable dans le dépôt | [E] l'encadrement portait sur la conception, sans revue approfondie du code. [M] aucune pull request sur GitHub, 1 seul commit. L'absence de PR montre seulement que GitHub n'a pas servi à relire, pas qu'aucune revue n'a eu lieu |
| H2 | Pression de la soutenance → raccourcis | **Confirmée par l'entretien** ; peu visible dans les règles | [E] défauts connus et solutions temporaires gardés pour tenir la date. [M] code commenté (S125) : 3 |
| H3 | Aucun test automatisé | **Confirmée** | [M] M5 : 0 test, 0 % de couverture |
| H4 | Pas de workflow Git ni de Definition of Done | **Confirmée** | [M] 1 seul commit, aucune branche de travail ni PR. [E] GitHub a servi à déposer la version finale |
| H5 | Un service « fourre-tout » | **Confirmée** | [M] `DomiAffaireServiceImpl` : CBO 78, WMC 206, 1 179 lignes, 1re classe CK |
| H6 | Pas de Docker, MongoDB à la main | **Non mesurée** | Le temps de mise en route n'a pas été chronométré |
| H7 | Pas de staging ni de déploiement automatisé | **Confirmée** | [M] audit : aucun outil de déploiement. [E] DORA v0 : ≈ 1 mise en service par mois, à la main |
| H8 | Identifiant codé en dur | **Confirmée** | [M] Gitleaks : 1 (`AuthServiceImpl.java:46`). [E] compromis gardé faute de temps |
| H9 | Dépendances anciennes et vulnérables | **Confirmée** | [M] S4 : 22 CVSS ≥ 9 corrigeables |
| H10 | Contrôle d'accès absent ou incomplet | **Confirmée** | [M] S1 0 / 4, S2 0 / 13 |
| H11 | Gestion d'erreurs recopiée | **Confirmée** | [M] AdminController 46 `try` / 56 `catch` ; S2147 : 21 |
| H12 | Aucune CI : les défauts ne sont pas vus | **Confirmée** | [M] build de production Angular en échec à v0, sans que rien ne le signale |
| H13 | Aucun seuil de qualité | **Confirmée** | [M] seulement 5 seuils du contrat atteints à v0, la plupart non atteints (chapitre Measure, section 6) |
| H14 | Contexte PFE : une seule mise en service | **Confirmée en partie** | [E] 4 mises en service (démonstrations), pas 1 |
| H15 | Pas d'historique Git d'origine | **Confirmée** | [M] 1 seul commit |

Les valeurs DORA v0 sont des estimations tirées de l'entretien : elles sont marquées [E].

### 2.5 La cause racine, technique et organisationnelle

Les trois diagrammes mènent à la même cause racine, vue de deux côtés :

- **Technique [M] :** aucun contrôle automatique. Pas de linter, pas de test, pas de pipeline, pas de scan des
  dépendances, pas de Quality Gate. Rien ne pouvait signaler les défauts mesurés (H3, H12, H13).
- **Organisationnelle [E] + [M] :** un seul développeur, sans revue de code ni workflow Git (1 commit, 0 PR), qui
  travaillait pour une date de soutenance et a arrêté le projet après (H1, H2, H4, H15). Le lien entre ce contexte et
  chaque défaut reste une hypothèse [H] ; l'absence de revue et de workflow, elle, est mesurée.

Chaque cause se corrige par une pratique DevOps, reprise dans le plan d'action (section 5) :

| Cause (preuve) | Défauts concernés | Pratique DevOps qui la corrige | Actions |
|---|---|---|---|
| Aucune revue de code, développeur seul, 1 commit, 0 PR [E] [M] | les 3 | Workflow Git, PR relues par un autre membre, `main` protégée | 13 |
| Aucun test automatisé [M] | erreurs mal gérées | Tests unitaires et d'intégration exécutés par la CI | 12, 22, 28 |
| Aucun pipeline : les défauts ne sont pas vus (build en échec) [M] | les 3 | Intégration continue | 14, 21 |
| Aucun linter ni seuil de qualité [M] | typage faible, erreurs mal gérées | Analyse statique et Quality Gate bloquant dans la CI | 2, 18, 19, 21, 23, 27 |
| Aucune surveillance des dépendances ni des secrets [M] | dépendances vulnérables | DevSecOps : Trivy / `npm audit` et Gitleaks dans la CI | 3, 17, 24 |
| Environnement monté à la main, mise en service manuelle [M] [E] | livraison fragile (section 4) | Conteneurisation, IaC, déploiement continu, supervision | 15, 26, 16, 25, 29 |

---

## 3. Localiser : les points chauds de dette technique

Le dépôt ne contient pas l'historique de développement d'origine. La commande de l'énoncé, lancée sur
`v0-baseline`, le montre [M] :

```bash
git log --format=format: --name-only v0-baseline | sort | uniq -c | sort -rn
```

Chaque fichier apparaît **1 fois** : le dépôt n'a qu'un commit à `v0-baseline`. La fréquence de modification ne
sépare donc aucun fichier. Les points chauds sont classés sur les **mesures seules** : score pondéré des constats
SonarQube et ESLint de chaque fichier. Le croisement avec l'historique sera possible en phase Control, sur
l'historique de la phase Improve (`v0-baseline..v1-final`).

| Rang | Fichier | Constats | Score pondéré | CBO | WMC | Lignes |
|---|---|---|---|---|---|---|
| 1 | `api/.../controllers/AdminController.java` | 101 | 360 | 41 | 157 | 545 |
| 2 | `web/src/assets/js/maps.js` | 108 | 324 | | | |
| 3 | `api/.../services/DomiAffaireServiceImpl.java` | 111 | 281 | 78 | 206 | 1 179 |
| 4 | `web/.../domiciliation-request.component.html` | 57 | 183 | | | |
| 5 | `api/.../controllers/AccountantController.java` | 52 | 178 | 20 | 68 | 243 |
| 6 | `web/src/assets/js/chart.js` | 59 | 177 | | | |
| 7 | `api/.../controllers/ClientController.java` | 48 | 164 | 26 | 57 | 239 |
| 8 | `web/src/assets/home/assets/css/animated.css` | 52 | 156 | | | |
| 9 | `api/.../ApiApplication.java` | 56 | 114 | 9 | 2 | 22 |
| 10 | `api/.../controllers/UserController.java` | 30 | 91 | 12 | 26 | 108 |

**Décisions.**
- **À traiter en priorité :** `DomiAffaireServiceImpl` et les 4 contrôleurs (Admin, Accountant, Client, User). Ils
  portent les `ResponseEntity<?>`, les `try/catch` recopiés, la duplication de l'API et les routes des défauts
  S1 / S2.
- **À traiter avec le défaut reproduit :** `domiciliation-request.component` (HTML et TS), composant du défaut
  « erreur à l'envoi de la demande de domiciliation ».
- **À traiter avec le défaut reproduit :** `in-progress-consultations.component.ts` (rang 14 de `points-chauds-v0.csv`), page du défaut
  « bouton sans effet dans la liste des consultations » (action 22) ; les 3 autres pages de la liste ont le même code.
- **Laissés en l'état, volontairement :** `maps.js`, `chart.js` et `animated.css`. Ce sont des fichiers du thème de
  la page d'accueil, sans lien avec un défaut reproduit ni avec un seuil du contrat.
- **`ApiApplication.java` :** 54 de ses 56 constats sont des commentaires mal formés (java:S7476) autour de code
  commenté. Il sera nettoyé en retirant ce code, sans refactoring.

---

## 4. Analyse du cycle de vie : où le temps se perd, pourquoi un déploiement échoue

Le cycle de livraison de v0 est reconstitué à partir de l'audit, des mesures et de l'entretien.

| Étape v0 | Comment | Où le temps se perd | Preuve |
|---|---|---|---|
| Coder | Sur le poste du développeur, sans branche ni PR | Aucun retour automatique : les défauts restent invisibles | [M] 1 commit, 0 PR ; aucune analyse statique |
| Vérifier | À la main (Postman, navigateur) | Chaque vérification est refaite à la main ; rien n'est rejoué | [E] ; [M] 0 test |
| Construire | IDE et `ng serve`, pas de build de production | Le build de production échoue, et rien ne le signale | [M] build Angular en échec |
| Mettre en service | Lancement à la main sur le poste du développeur, MongoDB local | Une modification attend la démonstration suivante | [E] ≈ 1 mise en service par mois ; délai médian ≈ 2 semaines |
| Constater un problème | Pendant la démonstration | L'erreur est découverte devant l'utilisateur | [E] 1 démonstration sur 4 en échec |
| Réparer | Le développeur corrige lui-même sur son poste | Réparation rapide, mais par une seule personne, sur un seul poste | [E] rétablissement < 1 heure |

**Pourquoi un déploiement échoue.** La cause précise de la démonstration en échec n'a pas été tracée. Ce qui est
mesuré, c'est ce qui rend une livraison fragile [M] :
- aucun test ne s'exécute avant la mise en service ;
- le build de production échoue ;
- l'environnement est monté à la main (base locale, variables comme `JWT_SECRET` à fournir).

Le lien entre ces faits et l'échec de cette démonstration reste une hypothèse [H].

**Ce que la phase Improve change.** D'après ce tableau, le temps se perd dans l'attente et les étapes manuelles, pas
dans le codage. La réponse est un pipeline :
- CI : tests et analyse à chaque PR ;
- CD : image Docker et `scripts/deploy.sh` vers le staging à chaque fusion.

---

## 5. Le plan d'action (feuille de route de la phase Improve)

Les cibles sont les seuils de `docs/contrat-qualite.md`. Chaque action a un responsable nommé, proposé selon les
périmètres de la phase Measure et validé par l'équipe.

| # | Défaut | Métrique témoin (v0) | Cause racine | Action | Cible | Responsable |
|---|---|---|---|---|---|---|
| 1 | Typage faible dans l'API | 130 `ResponseEntity<?>` [M] | Aucune règle de typage automatique (2.1) | Types de réponse explicites dans les contrôleurs modifiés | 0 sur le code nouveau ou modifié | Rihab |
| 2 | Typage faible dans le client | 405 `any` [M] | Aucune règle de typage automatique (2.1) | Règle `no-explicit-any` exécutée par la CI | `any` : 0 sur le code nouveau ou modifié | Firas |
| 3 | Dépendances vulnérables | S4 : 22 CVSS ≥ 9 ; 360 sans délai [M] | Aucune surveillance des dépendances (2.2) | Spring Boot dans une version maintenue, paquets npm concernés, retrait de jjwt 0.9.1, délai de correction écrit | 0 ; 0 | Wassim |
| 4 | Erreurs mal gérées (API) : traces de débogage | `System.out` 5 + `printStackTrace` 2 [M] | Journalisation utilisée seulement par endroits (2.3) | Journalisation Slf4j dans toutes les classes à la place de `System.out` et `printStackTrace` | 0 | Firas |
| 5 | Erreurs mal gérées (client) | 152 `console.*` ; page blanche du blog ; demande de domiciliation : message « An error occurred: true », CIN commençant par 0 accepté par le formulaire mais refusé par l'API (400), fichier de plus de 10 Mo envoyé sans contrôle [M] | Pas de traitement d'erreur commun (2.3) ; règles de saisie différentes entre le client et l'API | Retrait des `console.*` ; message d'erreur et état vide affichés dans les composants touchés ; même règle de CIN dans le formulaire et dans l'API ; contrôle de la taille des fichiers avant l'envoi, avec un message clair | 0 `console.*` ; défauts du blog et de la domiciliation (cas 4 et 5) non reproductibles | Firas |
| 6 | Code copié | Duplication globale : API 8,8 %, client 10,0 % (référence v0) [M] | Pas de revue de code ni d'analyse automatique | Factoriser le code recopié des contrôleurs pendant le découpage (action 7) ; contrôle de duplication dans le Quality Gate | ≤ 3 % sur le **nouveau code** (seuil du contrat ; la valeur globale v0 sert de référence, elle n'est pas comparée au seuil) | Rihab |
| 7 | Classe « fourre-tout » | M1 : S1200 4 classes, S104 1 fichier ; CBO max 78 [M] | Service unique sans découpage (H5) | Découper `DomiAffaireServiceImpl` par domaine | S1200 : 0 ; S104 : 0 | Rihab |
| 8 | Build de production en échec | 3 budgets de style dépassés [M] | Aucune CI (H12) | Corriger les styles concernés ; build de production dans la CI | Build réussi | Firas |
| 9 | Secret en dur | S3 : 1 (Gitleaks) [M] | Compromis gardé faute de temps (H8) | Code d'inscription comptable lu depuis l'environnement | 0 | Wassim |
| 10 | Contournement XSS | 2 `bypassSecurityTrustHtml` actifs [M] | Pas de contrôle de sécurité automatique | Retirer les 2 appels | 0 | Wassim |
| 11 | Contrôle d'accès limité au rôle | S1 0 / 4 ; S2 0 / 13 [M] | Pas de tests de sécurité (H3, H10) | Vérifier le propriétaire de la ressource sur les 13 routes ; fermer les lectures publiques | 4 / 4 ; 13 / 13 | Ines |
| 12 | Aucun filet de sécurité | M5 : 0 test, 0 % sur `services` [M] | Vérification manuelle seulement (H3) | ≥ 5 tests unitaires sur les points chauds + 2 tests d'intégration ; couverture publiée par la CI | ≥ 5 + 2, 0 en échec ; ≥ 60 % sur `services` | Ines |
| 13 | Pas de revue de code formelle | [E] aucune revue du code ; [M] 0 PR | Pas de revue (H1, H4) | Workflow `main` / `develop` / `feature/*` ou `refactor/*` : une branche par action de ce plan ; convention de commits `feat:`, `fix:`, `refactor:`, `test:`, `ci:`, `docs:`, `chore:` ; `main` protégée ; PR relues et commentées par un autre membre | ≥ 4 PR relues ; 0 push direct sur `main` | Rihab |
| 14 | Défauts vus trop tard | Build en échec ; aucune analyse automatique [M] | Aucune CI (H12) | Pipeline GitHub Actions déclenché à chaque push sur `develop` et `main` et à chaque PR, en stages aux jobs nommés : build → tests → analyse → artefact | Pipeline vert à chaque PR ; un test en échec fait échouer le pipeline ; artefact publié | Ines |
| 15 | Environnement monté à la main | Aucun `Dockerfile` ni fichier compose dans le dépôt, MongoDB installé à la main (audit DevOps) [M] ; mise en service manuelle [E] | Pas de Docker ni de staging (H7) | Dockerfile multi-étapes (build, puis exécution sur une image minimale) ; `compose.yaml` avec l'application, MongoDB et un volume ; configuration sensible en variables d'environnement, documentée dans `.env.example` | `docker compose up` sur un poste vierge ; taille de l'image avant / après, portée au tableau de bord | Firas |
| 16 | Livraison rare et manuelle | DORA : ≈ 1 / mois ; délai médian ≈ 2 semaines [E] | Pas de déploiement automatisé (H7, H14) | CD : image taguée, registre, `scripts/deploy.sh` vers le staging ; le staging sert aux mesures de qualité en usage (action 25) | Déploiement à chaque fusion sur `main` ; fréquence et délai de mise en production relevés dans les traces du pipeline | Wassim |
| 17 | Défauts de sécurité non détectés | S3, S4 mesurés à la main [M] | Aucune surveillance automatique (2.2) | 2 contrôles dans la CI : Gitleaks + Trivy / `npm audit` | Pipeline rouge si secret ou CVSS ≥ 9 | Wassim |
| 18 | Retour en arrière possible | Aucun seuil appliqué (H13) [M] | Aucun seuil de qualité (H13) | Quality Gate SonarQube configuré avec les seuils du contrat (pas ceux par défaut de l'outil), dont la couverture du nouveau code ; chaque membre écrit les tests du code qu'il modifie | Couverture du nouveau code ≥ 80 % ; 1 pipeline vert + 1 pipeline rouge provoqué par un commit qui franchit un seuil | Rihab |
| 19 | Faiblesses ISO/IEC 5055 | Sécurité : API 2, client 17 ; Maintenabilité : API 2 ; Fiabilité API 46 pour information [M] | Aucun contrôle automatique (2.5) | Profil SonarQube des règles ISO, rapport ISO 5055 produit par la CI, condition du Quality Gate sur les nouvelles occurrences | 0 nouvelle occurrence en Maintenabilité et en Sécurité | Ines |
| 20 | Erreurs mal gérées (API) : traduction des exceptions recopiée | AdminController 46 `try` / 56 `catch` ; S2147 : 21 `catch` identiques [M] | Pas de traitement d'erreur commun (2.3) | Gestionnaire d'exceptions commun (`ApplicationExceptionHandler`) à la place des `try/catch` recopiés, même format de réponse `{"message": …}` | S2147 : 0 | Rihab |
| 21 | Quality Gate non bloquant | Aucun seuil appliqué (H13) [M] | Aucun seuil de qualité (H13) | Étape du pipeline qui attend le résultat du Quality Gate et fait échouer le build s'il est rouge | Fusion refusée si un seuil est franchi | Ines |
| 22 | Commandes sans effet dans la liste des consultations (comptable) | Défaut confirmé : Print, Filters et Search sans effet, même code dans les 4 pages de la liste [M] | Aucune méthode Angular derrière ces commandes ; aucun test ni revue (H1, H3) | Correction (`fix`), comme décidé au questionnaire : Search et Filters filtrent la liste déjà affichée, Print lance l'impression du navigateur ; aucune fonction nouvelle | Défaut non reproductible sur les 4 pages | Rihab |
| 23 | Méthodes trop difficiles à lire | M3 complexité cognitive > 15 (S3776) : API 1 (`DeadlineServiceImpl`, 18), client 1 (`auth.service.ts`, 17) [M] | Aucun seuil appliqué (H13) | Simplifier les 2 méthodes (extraction de méthodes) | 0 | Firas |
| 24 | Configuration de sécurité permissive | S1 SonarQube : `java:S5122` (CORS ouvert à toutes les origines, `SimpleCorsFilter.java`), `java:S4502` (CSRF désactivé, `WebSecurityConfiguration.java`), `typescript:S2245` (`Math.random`, `categories.component.ts`) [M] | Aucune analyse de sécurité automatique (2.5) | CORS limité à l'adresse du client ; CSRF : API sans session (JWT), alerte revue dans SonarQube avec la justification écrite ; `Math.random` : remplacé ou revu avec justification | 0 vulnérabilité (note A) hors fichiers du thème (`src/assets`), avec la même analyse qu'en v0 (sans exclusion) ; les vulnérabilités du thème sont comptées à part | Ines |
| 25 | Qualité en usage non suivie | U1 : 91 % (32 / 35) [M] ; U2 et U3 : pas de valeur v0 (questionnaire §6) | Pas d'environnement stable pour des sessions comparables (H7) | Session v0 complémentaire avant toute modification du code (tâche C2 chronométrée, SUS standard), puis même session sur le staging v1 | U1 ≥ 78 % ; U2 : pas de hausse significative ; U3 : moyenne ≥ 68 et pas de baisse significative | Ines (protocole et calcul, fait) ; Wassim (sessions v0 et v1 sur le staging) |
| 26 | Environnement non reconstructible | Aucune description de l'environnement en code (audit DevOps) [M] | Environnement monté à la main (H6, H7) | Infrastructure as Code dans `infra/` : environnements d'exécution et de mesure décrits en code (compose paramétré par environnement, script d'approvisionnement documenté) | Un tiers reconstruit l'environnement sans poser de question | Firas |
| 27 | Seuils déjà atteints sans protection | DIT > 7 : 0 ; complexité cyclomatique > 20 : 0 ; ratio de dette : A [M] | Aucun seuil appliqué (H13) | Conditions correspondantes dans le Quality Gate (action 18) | Aucune régression en v1 | Rihab |
| 28 | Contrôles d'authenticité non rejoués | S3 : inscription comptable 2 / 2, jetons JWT 3 / 3 (mesurés à la main) [M] | Aucun test automatisé (H3) | Tests S3 rejoués par la CI | 100 % maintenu en v1 | Wassim |
| 29 | Panne découverte par l'utilisateur | Aucun endpoint de santé ni smoke test (audit DevOps) [M] | Aucune supervision (audit DevOps) | Endpoint de santé et smoke test lancé par le pipeline après chaque déploiement | Pipeline en échec si l'application ne répond pas | Wassim |
| 30 | Documentation absente | Seulement le README par défaut d'Angular (audit DevOps) [M] | Développeur seul, aucune documentation (H1) | README du projet : présentation, prérequis, lancement, tests, Docker Compose, pipeline, seuils du Quality Gate, contribution | Un nouveau membre démarre seul | Wassim |

**Laissé en l'état, volontairement :**
- **Fichiers du thème** (`src/assets/` : `maps.js`, `chart.js`, `animated.css`) : aucun défaut reproduit ni seuil du
  contrat ne les concerne.
- **Conventions et code mort** (3e motif) : corrigés seulement dans les fichiers déjà modifiés par les autres
  actions, pas en masse.
- **`any`, joker et duplication dans le code non modifié** : le contrat fixe ces seuils sur le nouveau code. Les 405
  `any`, les 130 `ResponseEntity<?>` et la duplication globale restent la référence v0.
- **Accessibilité** (7e motif) : aucun seuil dans le contrat ; mesurée en v1 avec les mêmes réglages, pour
  information.
- **Mise à jour majeure d'Angular** : les 11 paquets critiques du client sont des dépendances indirectes, surtout des
  outils de build. Seules les alertes CVSS ≥ 9 dont le correctif a plus d'un mois sont visées (action 3).

---

## 6. Limites

- **Pas d'historique d'origine :** les points chauds reposent sur les mesures seules.
- **Duplication :** le nombre de duplications distinctes est une borne haute (blocs / 2).
- **Gravités choisies par l'équipe** pour les résultats sans niveau (tests S1 / S2, Gitleaks, ESLint, duplication).
  Elles sont écrites dans le script ; sans gravité, les 5 premiers motifs restent les mêmes.
- **Entretien :** une seule source, après coup. Ses explications sont marquées [E] ; un lien de cause à effet n'est
  dit « montré » que si une mesure l'appuie.
- **Deux analyses SonarQube** (export complet des issues et export M1 de référence) : le Pareto v1 devra être
  recalculé avec le même profil et le même script.
- **Export du client sans les types d'Angular :** 4 `typescript:S1874` au lieu de 15 (section 1.3). L'écart ne
  change aucun rang ; le Pareto v1 sera calculé sur une analyse faite avec `node_modules`.
