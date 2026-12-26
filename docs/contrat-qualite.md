# Contrat de qualité — DomiAffaire

**Normes :** ISO/IEC 25010:2023 (qualité du produit), ISO/IEC 25019:2023 (qualité à l'utilisation), ISO/IEC 5055:2021 (qualité du code source).

**Code de référence :** tag `v0-baseline` (commit `84216f3`). Périmètre : `api` (Spring Boot) et `web-client-07-06-2024` (Angular 15).

Ce fichier dit **ce que nous mesurons**, **avec quel outil**, et **à partir de quel seuil** le résultat est acceptable. Les seuils sont les cibles de `v1-final`.

**Règles du contrat :**
- Chaque seuil vient d'une **source publiée** : une norme, la documentation officielle d'un outil, ou une publication d'auteurs reconnus. La colonne « Source » renvoie à la section 5, qui cite le passage exact.
- Un seuil est une **valeur fixe**. Il ne dépend pas de la mesure v0.
- Les chiffres v0 cités ici viennent de la **lecture du code**. Les mesures faites avec les outils seront dans `docs/mesures/v0/`.
- Un seuil ne change que par un commit qui donne sa nouvelle source. On ne change jamais un seuil pour faire passer le Quality Gate.

---

## 1. Caractéristiques retenues

Nous retenons **2 caractéristiques** d'ISO/IEC 25010 (l'énoncé en demande 2 à 4).

| Caractéristique | Pourquoi |
|---|---|
| **Maintenabilité** | L'application a été écrite par une seule personne, sans revue et sans test. Une seule classe, `DomiAffaireServiceImpl`, contient 1 585 lignes (1 397 non vides), 89 méthodes et utilise 14 repositories. Les contrôleurs répètent 104 blocs `try` (133 `catch`). Aujourd'hui, aucun test ne vérifie qu'une correction ne casse rien. |
| **Sécurité** | L'application garde des données personnelles et des documents d'entreprise. Elle a 4 rôles : visiteur, client, comptable, admin. Dans le code : des routes publiques renvoient l'utilisateur avec le hash de son mot de passe ; 13 routes de modification ne vérifient pas à qui appartient la ressource ; un code d'inscription comptable est écrit en dur. |

**Sous-caractéristiques.** Pour la Maintenabilité, nous gardons les 5 : modularité, réutilisabilité, analysabilité, modifiabilité, testabilité. Pour la Sécurité, nous gardons la confidentialité, l'intégrité, l'authenticité et la résistance. Nous ne gardons pas la *non-répudiation* ni la *responsabilité* : elles demandent un journal d'audit, que l'application n'a pas. L'ajouter serait une nouvelle fonctionnalité, et l'énoncé l'interdit [EXAM].

**Ce que le questionnaire a montré** (8 répondants ; réponses brutes dans `docs/mesures/v0/questionnaire-reponses.csv`, analyse et actions dans `docs/define/questionnaire.md`). La confiance pour confier les documents de l'entreprise est moyenne : 2,5 sur 4, et aucun répondant n'est « tout à fait d'accord », ce qui confirme le choix de la Sécurité. Les testeurs signalent des défauts : bouton sans effet dans la liste des consultations (2), erreur à l'envoi d'une demande de domiciliation (1), page blanche ou chargement sans fin sur le blog (2) ; il faut pouvoir les corriger sans en créer d'autres, ce qui confirme le choix de la Maintenabilité (tests, M5). 91 % des tâches sont réussies sans aide, mais le dépôt d'une demande de domiciliation est la tâche la plus difficile (2 échecs sans aide sur 8). Les demandes de brouillon, de version mobile et de formulaire plus court sont hors périmètre : ce seraient de nouvelles fonctionnalités.

---

## 2. Modèle de qualité du produit : Maintenabilité

| ID | Sous-caractéristique | Mesure | Outil | Seuil v1 | Source |
|---|---|---|---|---|---|
| M1 | Modularité | Classes couplées à trop d'autres classes (règle S1200) | SonarQube | **0 classe couplée à plus de 20 classes** | [SQ-RULES] |
| M1 | Modularité | Fichiers trop longs (règle S104) | SonarQube | **0 fichier de plus de 750 lignes** | [SQ-RULES] |
| M1 | Modularité | Profondeur d'héritage (DIT) | CK | **0 classe avec plus de 7 niveaux d'héritage** | [ISO] |
| M2 | Réutilisabilité | % de lignes dupliquées dans le nouveau code | SonarQube | **≤ 3 %** | [SQ-QG] |
| M3 | Analysabilité | `System.out` / `System.err` (règle S106) et `printStackTrace` (règle S1148) dans l'API | SonarQube | **0** (24 à v0) | [SQ-RULES] |
| M3 | Analysabilité | `console.log` dans le client | ESLint, règle `no-console` | **0** (167 à v0) | [ESLINT] |
| M3 | Analysabilité | Méthodes trop difficiles à lire : complexité cognitive (règle S3776) | SonarQube | **0 méthode au-dessus de 15** | [SQ-RULES] |
| M3 | Analysabilité | Méthodes avec trop de chemins : complexité cyclomatique | SonarQube | **0 méthode au-dessus de 20** | [ISO] |
| M4 | Modifiabilité | Ratio de dette technique | SonarQube | **strictement inférieur à 5 %** (note A) | [SQ-MET] |
| M4 | Modifiabilité | `any` dans le code TypeScript nouveau ou modifié | typescript-eslint, règle `no-explicit-any` | **0** (405 dans tout le client à v0) | [TS-ESLINT], [SQ-QG] |
| M5 | Testabilité | Couverture des lignes du nouveau code | JaCoCo + SonarQube | **≥ 80 %** | [SQ-QG] |
| M5 | Testabilité | Couverture des lignes du package `services` | JaCoCo | **≥ 60 %** | [GOOGLE] |
| M5 | Testabilité | Nombre de tests et tests en échec | JUnit, Maven Surefire | **au moins 5 tests unitaires et 2 tests d'intégration ; 0 test en échec** | [EXAM], [SUREFIRE] |

**Explications**

- **M1 Modularité.** Presque tout le problème est dans `DomiAffaireServiceImpl` : cette classe gère les comptes, les blogs, la FAQ, les packs, les contrats, les fichiers et le chat.
  - 20 et 750 sont les **valeurs par défaut** des règles S1200 et S104 de SonarQube. S1200 compte les classes dont une classe dépend : c'est notre mesure du couplage.
  - 7 niveaux d'héritage est la **valeur par défaut d'ISO 5055** (CWE-1074). L'outil CK calcule cette mesure (DIT).
  - S1200 et S104 ne sont pas dans le profil « Sonar way ». Nous les activons dans le profil du projet **avant** la mesure v0.
- **M2 Réutilisabilité.** Le même code (appeler le service, attraper l'exception, écrire le message) est copié dans tous les contrôleurs. Ces copies se corrigent en mettant les erreurs dans la classe `ApplicationExceptionHandler`, qui existe déjà. Le seuil de 3 % est une condition du Quality Gate « Sonar way ». Le format des réponses lu par Angular (`{"message": …}`) ne doit pas changer : les tests d'intégration (M5) le vérifient.
- **M3 Analysabilité.** Pour trouver une panne, il faut des logs. Or l'API a 20 `System.out.println`, 4 `printStackTrace` et seulement 5 vrais appels de log ; le client a 167 `console.log`.
  - Les règles S106, S1148 et `no-console` signalent **chaque** occurrence, d'où le seuil 0.
  - S106 est dans « Sonar way » ; S1148 est activée en plus.
  - Pour `no-console`, l'option `allow` garde `console.warn` et `console.error`, qui servent aux vraies erreurs.
  - 15 est la valeur par défaut de la règle S3776. 20 est la valeur par défaut d'ISO 5055 pour la complexité cyclomatique (CWE-1121).
- **M4 Modifiabilité.**
  - SonarQube donne la **note A** quand le ratio de dette est **au plus 5 %** (la dette est le temps pour corriger les défauts, divisé par le temps pour écrire le code). Nous demandons **strictement moins de 5 %** : un projet sous cette limite a toujours la note A.
  - Côté client, le type `any` empêche le compilateur de trouver les erreurs de type. La règle `no-explicit-any` fait partie de la configuration recommandée de typescript-eslint. Nous l'appliquons au code nouveau ou modifié, comme la condition « aucune nouvelle issue » du Sonar way.
  - Le total de `any` est compté en v0 et en v1 avec la même commande : `grep -rEo ':\s*any\b|<any>|as any|any\[\]' --include=*.ts src | wc -l`.
- **M5 Testabilité.** Aujourd'hui il y a 0 test.
  - 80 % sur le nouveau code est une condition du Quality Gate « Sonar way ». Le code que nous réécrivons compte comme du nouveau code.
  - 60 % sur le package `services` est le niveau « acceptable » publié par Google. Ce package contient la logique métier ; les contrôleurs sont testés par les tests d'intégration (M2, S1, S2).
  - Le minimum de 5 tests unitaires et 2 tests d'intégration vient de l'énoncé.
  - Maven Surefire arrête le build dès qu'un test échoue (`testFailureIgnore` vaut `false` par défaut) : l'outil applique lui-même le seuil « 0 test en échec ».
  - Aucun service n'est exclu de la couverture. Ce périmètre est fixé maintenant, il est le même dans JaCoCo et dans SonarQube, et il ne change pas après la mesure v0.

---

## 3. Modèle de qualité du produit : Sécurité

| ID | Sous-caractéristique | Mesure | Outil | Seuil v1 | Source |
|---|---|---|---|---|---|
| S1 | Confidentialité | Lectures interdites qui sont bien refusées (liste L1, 4 cas) | JUnit + MockMvc | **4 / 4** | [ASVS], [OWASP-API] |
| S1 | Confidentialité | Vulnérabilités ; security hotspots revus | SonarQube | **0 vulnérabilité (note de sécurité A)** ; **100 % des hotspots revus** | [SQ-QG] |
| S2 | Intégrité | Routes de modification qui refusent d'agir sur la ressource d'un autre utilisateur | JUnit + MockMvc | **13 / 13** | [ASVS], [OWASP-API] |
| S3 | Authenticité | Secrets ou identifiants écrits en dur, dans le code et dans l'historique Git | Gitleaks (+ règle personnalisée), SonarQube | **0** | [ASVS], [ISO], [EXAM] |
| S3 | Authenticité | Inscriptions comptables sans code valide qui sont refusées | JUnit + MockMvc | **100 %** | [ASVS] |
| S3 | Authenticité | Jetons JWT mal signés ou expirés qui sont refusés | JUnit + MockMvc | **100 %** | [ASVS] |
| S4 | Résistance | Vulnérabilités critiques des dépendances (score CVSS ≥ 9,0) dont le correctif existe depuis plus d'un mois | `npm audit`, OWASP Dependency-Check ou Trivy | **0** | [CVSS], [PCI] |
| S4 | Résistance | Vulnérabilités de dépendances restantes sans délai de correction écrit | `npm audit`, OWASP Dependency-Check ou Trivy | **0** | [ASVS] |
| S4 | Résistance | Appels actifs à `bypassSecurityTrustHtml` sur du contenu écrit par un utilisateur | SonarQube, recherche dans le code | **0** (2 à v0) | [ANGULAR], [ISO] |

**Liste L1 (S1)**
1. `GET /api/auth/clients` sans jeton doit être refusé.
2. `GET /api/auth/{email}` sans jeton doit être refusé.
3. `GET /api/clients/{email}` sur un autre client doit être refusé.
4. Aucune réponse ne doit contenir le hash du mot de passe.

**Les 13 routes de S2.** Chaque route a un test qui vérifie le refus.
- Client : `update-profile`, `change-password`, `consultion-request`, `domiciliation-request`, `response-client/accept`, `response-client/reject`.
- Comptable : `update-profile`, `consultation-requests/accept`, `consultation-requests/reject`, `change-password`, `PUT` et `DELETE blogs/{id}`.
- Utilisateur : `delete/{email}`.

Les 4 routes les plus graves sont testées en premier : `DELETE /api/users/delete/{email}`, `PUT /api/clients/update-profile/{id}`, `DELETE /api/clients/consultion-request/{id}` et `POST /api/clients/domiciliation-requests/response-client/accept/{id}`.

**Explications**

- **Pourquoi l'OWASP pour S1 et S2.** ISO 5055 ne contient aucune faiblesse liée aux droits d'accès (pas de CWE-639, 862 ni 863). Nous utilisons donc l'**OWASP ASVS 5.0**, une liste d'exigences de sécurité à vérifier, et l'**OWASP API Security Top 10 2023**. Une exigence ASVS est respectée ou non : une seule route non protégée suffit pour ne pas la respecter. D'où les seuils 4 / 4, 13 / 13 et 100 %.
- **S1 Confidentialité.**
  - `/api/auth/**` est ouvert à tous (`permitAll`). Les routes `/api/auth/clients` et `/api/auth/{email}` renvoient l'objet `User` entier.
  - Le champ `pwd` n'a pas `@JsonIgnore`, et `getPassword()` l'envoie aussi sous le nom `password`. C'est un champ qui ne devrait pas être visible (ASVS 8.2.3, OWASP API3:2023). La correction passe par un DTO, c'est-à-dire un objet qui ne contient que les champs autorisés.
  - Lire le profil d'un autre client, c'est accéder à un objet sans en avoir le droit (ASVS 8.2.2, OWASP API1:2023).
  - « 0 vulnérabilité » et « 100 % des hotspots revus » sont des conditions du Quality Gate « Sonar way ».
- **S2 Intégrité.** Pour ces 13 routes, le code ne vérifie pas que l'utilisateur connecté est le propriétaire de la ressource. Par exemple, un client peut supprimer n'importe quel compte (ASVS 8.2.2, OWASP API1:2023). Le contrôle ajouté suit les règles métier : le propriétaire peut agir, et un rôle peut agir quand la règle le prévoit (par exemple, un comptable traite une demande de consultation).
- **S3 Authenticité.**
  - ASVS 13.3.1 : les secrets ne doivent pas être dans le code source. ISO 5055 classe les identifiants écrits en dur comme faiblesse (CWE-798). L'énoncé interdit tout secret dans l'historique Git.
  - Le code comptable `"abcd"` (`AuthServiceImpl.java:46`) permet à n'importe qui de créer un compte comptable, donc d'obtenir un rôle sans permission (ASVS 8.2.1). Gitleaks ne trouve pas ce genre de valeur avec ses règles par défaut : nous ajoutons une règle personnalisée.
  - `JwtUtil` vérifie déjà la signature et l'expiration des jetons à v0. Les tests (ASVS 9.1.1 pour la signature, 9.2.1 pour `exp` et `nbf`) vérifient que cela reste vrai.
- **S4 Résistance.**
  - « Critique » suit la définition officielle de CVSS v3.1 : un score de 9,0 à 10,0.
  - PCI DSS 6.3.3 demande d'installer le correctif d'une vulnérabilité critique **dans le mois qui suit sa publication**, même si ce correctif demande une mise à jour majeure d'Angular.
  - Pour les autres vulnérabilités, ASVS 15.1.1 demande d'écrire un **délai de correction selon le risque**, et ASVS 15.2.1 demande qu'aucun composant ne dépasse ce délai. Chaque vulnérabilité restante est donc écrite dans `docs/mesures/v1/` avec sa CVE, son score, son délai et la raison pour laquelle elle reste.
  - Le `pom.xml` contient deux versions de jjwt (0.9.1 et 0.11.5).
  - Les 2 `bypassSecurityTrustHtml` actifs (6 autres sont en commentaire) coupent la protection d'Angular sur le contenu des blogs, écrit par des utilisateurs. La documentation d'Angular dit que faire confiance à une valeur qui peut être malveillante ajoute une faille de sécurité : ici, une faille XSS (CWE-79, dans ISO 5055).

**Mesure ISO 5055.**
- **Ce qu'on mesure :** le nombre d'occurrences des faiblesses CWE listées par ISO/IEC 5055:2021, pour la Maintenabilité et la Sécurité.
- **Outil :** [sonarqube-iso5055](https://github.com/inesCherif/sonarqube-iso5055). Il relie chaque règle SonarQube à ISO 5055 grâce à son étiquette CWE. Il indique aussi les CWE d'ISO 5055 qu'aucune règle SonarQube ne vérifie.
- **Seuil :** **0 nouvelle occurrence ISO 5055 entre v0 et v1**. ISO 5055 compte les occurrences mais ne fixe pas de cible (clause 9) : nous appliquons aux règles ISO la condition « aucune nouvelle issue » du Quality Gate « Sonar way » [SQ-QG]. Le total par caractéristique est publié en v0 et en v1.
- **Limite :** peu de règles de maintenabilité de SonarQube ont une étiquette CWE, donc ce compte est trop bas pour la Maintenabilité. M1 à M4 la mesurent directement.

---

## 4. Modèle de qualité à l'utilisation

Ces mesures se font sur l'application qui tourne (staging). Norme : ISO/IEC 25019:2023, caractéristique **Bénéfice**, sous-caractéristique **Utilisabilité**, qui regroupe l'efficacité, l'efficience et la satisfaction. Il faut au moins 5 répondants [EXAM]. Les réponses brutes (export Google Forms, sans noms) sont publiées dans `docs/mesures/v0/` et `docs/mesures/v1/`.

| ID | Caractéristique | Mesure | Outil | Seuil | Source |
|---|---|---|---|---|---|
| U1 | Utilisabilité (efficacité) | % de tâches réussies sans aide | Session de test + formulaire | **≥ 78 %** | [SAURO-T] |
| U2 | Utilisabilité (efficience) | Temps pour déposer une demande de domiciliation | Chronomètre + formulaire | **Pas de hausse significative entre v0 et v1** (test t unilatéral sur le logarithme des temps, α = 0,05) | [QUX], [FISHER] |
| U3 | Utilisabilité (satisfaction) | Score SUS (10 questions, réponses de 1 à 5, score sur 100) | Google Forms | **Moyenne v1 ≥ 68** et **pas de baisse significative entre v0 et v1** (test t unilatéral, α = 0,05) | [SUS], [SUS-68], [QUX], [FISHER] |

**Explications**

- **U1.** Les utilisateurs doivent pouvoir faire seuls leurs tâches principales : s'inscrire, déposer une demande de domiciliation et la suivre. Sur plus de 1 100 tâches de tests d'utilisabilité, le taux moyen de réussite est de **78 %** (Sauro). Nous prenons cette valeur comme seuil.
- **U2.** Les temps de tâche ne suivent pas une loi normale. Sauro et Lewis conseillent donc de comparer les **logarithmes** des temps avec un test t. Le seuil α = 0,05 est le seuil statistique classique (Fisher).
  - Les conditions sont les mêmes en v0 et en v1 : même scénario, mêmes documents fictifs, même environnement Docker (v0 est construite depuis son tag, comme v1).
  - Les testeurs changent entre v0 et v1, avec un profil proche. Les mêmes testeurs iraient plus vite la deuxième fois, parce qu'ils connaîtraient déjà les écrans.
  - La session chronométrée v0 se fait au début de la phase Measure, avant de modifier le code.
- **U3.** L'énoncé demande le **SUS**. Nous utilisons le questionnaire standard de Brooke : 10 questions, réponses de 1 à 5.
  - Calcul : questions impaires = réponse − 1 ; questions paires = 5 − réponse ; on additionne, puis on multiplie par 2,5.
  - **68** est le score SUS moyen publié par Lewis et Sauro.
  - Pour comparer v0 et v1, nous utilisons le même test que pour U2, sans logarithme.
  - Le résultat est publié avec : nombre de répondants, moyenne, médiane, minimum, maximum, écart type.
  - Limite : avec 5 à 10 répondants, le test ne voit que les grandes différences.

---

## 5. Sources (passage exact)

| Réf. | Source | Passage utilisé |
|---|---|---|
| [ISO] | ISO/IEC 5055:2021, *Automated source code quality measures*, clauses 7, 8 et 9 | Motif 8.2.120 (CWE-1074) : héritage, valeur par défaut 7 niveaux. Motif 8.2.117 (CWE-1121) : complexité cyclomatique, valeur par défaut 20. Clause 7.4 : CWE-798 (identifiants en dur) et CWE-79 (XSS) ; aucun CWE-639, 862 ou 863. Clause 9 : la mesure est un nombre d'occurrences. |
| [SQ-QG] | SonarSource, *Introduction to quality gates*, SonarQube Community Build — https://docs.sonarsource.com/sonarqube-community-build/quality-standards-administration/managing-quality-gates/introduction-to-quality-gates | « The Sonar way quality gate has four conditions: No new issues are introduced; All new Security Hotspots are reviewed; New code test coverage is greater than or equal to 80.0%; Duplication in the new code is less than or equal to 3.0% ». |
| [SQ-MET] | SonarSource, *Metrics definition*, SonarQube Community Build — https://docs.sonarsource.com/sonarqube-community-build/user-guide/code-metrics/metrics-definition | « The default Maintainability rating scale (sqale_rating) is: A ≤ 5% to 0% ; B ≥ 5% to <10% … ». |
| [SQ-RULES] | SonarSource, règles SonarJava, code source officiel — https://github.com/SonarSource/sonar-java | `java-checks/.../design/ClassCouplingCheck.java` (S1200) : `DEFAULT_MAX = 20`. `TooManyLinesOfCodeInFileCheck.java` (S104) : `DEFAULT_MAXIMUM = 750`. `CognitiveComplexityMethodCheck.java` (S3776) : `DEFAULT_MAX = 15`. Profil `sonar-java-plugin/src/main/resources/profiles/Sonar_way/` : contient S106 et S3776 ; ne contient pas S1148, S1200 ni S104. |
| [ESLINT] | OpenJS Foundation, ESLint, règle `no-console` — https://eslint.org/docs/latest/rules/no-console | « This rule disallows calls or assignments to methods of the console object. » Option `allow`. |
| [TS-ESLINT] | typescript-eslint, règle `no-explicit-any` — https://typescript-eslint.io/rules/no-explicit-any/ | « This rule reports on explicit uses of the any keyword as a type annotation. » « Extending "plugin:@typescript-eslint/recommended" … enables this rule. » |
| [GOOGLE] | C. Arguelles, M. Ivanković, A. Bender, *Code Coverage Best Practices*, Google Testing Blog, 7 août 2020 — https://testing.googleblog.com/2020/08/code-coverage-best-practices.html | « Although there is no "ideal code coverage number," at Google we offer the general guidelines of 60% as "acceptable", 75% as "commendable" and 90% as "exemplary." » |
| [SUREFIRE] | Apache Maven, *surefire:test* — https://maven.apache.org/surefire/maven-surefire-plugin/test-mojo.html | `testFailureIgnore` : « Set this to "true" to ignore a failure during testing. Its use is NOT RECOMMENDED … Default: false ». |
| [EXAM] | Énoncé *Projet de fin de module DevOps × Qualité*, ISAMM 3INLOG 2026-2027 | 2 à 4 caractéristiques ISO 25010 ; au moins 5 tests unitaires et 2 tests d'intégration ; aucun secret dans Git ; pas de nouvelle fonctionnalité ; questionnaire d'au moins 5 répondants ; SUS. |
| [OWASP-API] | OWASP, *API Security Top 10 2023* — https://owasp.org/API-Security/editions/2023/en/0x11-t10/ | « API1:2023 - Broken Object Level Authorization » ; « API3:2023 - Broken Object Property Level Authorization ». |
| [ASVS] | OWASP, *Application Security Verification Standard 5.0.0* (2025) — https://github.com/OWASP/ASVS/tree/master/5.0/en | 8.2.1 : « function-level access is restricted to consumers with explicit permissions ». 8.2.2 : « data-specific access is restricted … to mitigate insecure direct object reference (IDOR) and broken object level authorization (BOLA) ». 8.2.3 : « field-level access is restricted … to mitigate broken object property level authorization (BOPLA) ». 9.1.1 : tokens « validated using their digital signature or MAC ». 9.2.1 : « for JWTs, the claims 'nbf' and 'exp' must be verified ». 13.3.1 : « Secrets must not be included in application source code or included in build artifacts. » 15.1.1 : la documentation « defines risk based remediation time frames for 3rd party component versions with vulnerabilities ». 15.2.1 : « only contains components which have not breached the documented update and remediation time frames ». |
| [CVSS] | FIRST, *CVSS v3.1 Specification Document*, Table 14 — https://www.first.org/cvss/v3.1/specification-document | « Low 0.1 - 3.9 ; Medium 4.0 - 6.9 ; High 7.0 - 8.9 ; Critical 9.0 - 10.0 ». |
| [PCI] | PCI Security Standards Council, *PCI DSS v4.0.1*, exigence 6.3.3, et FAQ 1597 — https://www.pcisecuritystandards.org/faqs/1597/ | Les correctifs des vulnérabilités critiques doivent être installés dans le mois qui suit leur publication. |
| [ANGULAR] | Angular, guide *Security*, partie « Trusting safe values » — https://angular.dev/best-practices/security | « If you trust a value that might be malicious, you are introducing a security vulnerability into your application. » |
| [SAURO-T] | J. Sauro, *What Is A Good Task-Completion Rate?*, MeasuringU, 2011 | « in over 1,100 tasks the average task completion rate is a 78% ». |
| [SUS] | J. Brooke, « SUS: A "quick and dirty" usability scale », dans P. W. Jordan et al. (dir.), *Usability Evaluation in Industry*, Taylor & Francis, 1996, p. 189-194 | Les 10 questions et le calcul du score. |
| [SUS-68] | J. R. Lewis, J. Sauro, « Item Benchmarks for the System Usability Scale », *Journal of Usability Studies*, 13(3), 2018, p. 158-167 — https://uxpajournal.org/wp-content/uploads/sites/7/pdf/JUS_Lewis_May2018.pdf | Score SUS moyen (note C, milieu de l'échelle de Sauro et Lewis) = 68. |
| [QUX] | J. Sauro, J. R. Lewis, *Quantifying the User Experience: Practical Statistics for User Research*, 2e éd., Morgan Kaufmann, 2016, chapitre 5 | Comparer deux moyennes (notes et temps de tâche) ; utiliser le logarithme des temps. |
| [FISHER] | R. A. Fisher, *Statistical Methods for Research Workers*, Oliver & Boyd, 1925 | Seuil de signification classique de 0,05. |
