# Contrat de qualité — DomiAffaire

**Norme :** ISO/IEC 25010:2023 (produit), ISO/IEC 25019:2023 (qualité à l'utilisation), ISO/IEC 5055:2021 (code source).

**Code de référence :** tag `v0-baseline` (commit `84216f3`), périmètre `api` (Spring Boot) + `web-client-07-06-2024` (Angular 15).

Les seuils sont des cibles pour `v1-final`. Les chiffres v0 cités ici viennent de la **lecture du code** ; les mesures outillées (SonarQube, CK, JaCoCo, npm audit, Trivy, Gitleaks) sont en attente dans `docs/mesures/v0/`. Les seuils marqués *provisoire* dépendent de ces mesures : ils seront confirmés ou convertis en valeurs absolues après Measure, sans être abaissés pour faire passer le Quality Gate. Un seuil ne change que par un commit qui donne sa justification.

---

## 1. Caractéristiques retenues

| Caractéristique | Pourquoi (nature de l'application et indices du code) |
|---|---|
| **Maintenabilité** | L'application a été écrite par une seule personne, sans revue ni test. Une seule classe, `DomiAffaireServiceImpl`, concentre 1 585 lignes (1 397 non vides), 89 méthodes et 14 repositories. Les contrôleurs recopient 104 blocs `try` (133 clauses `catch`). Le questionnaire v0 (8 répondants) remonte des défauts qu'il faut pouvoir corriger sans en créer d'autres : bouton sans effet dans la liste des consultations (2), erreur à l'envoi d'une demande de domiciliation (1), page blanche ou chargement sans fin sur le blog (2) ; aucun test ne protège aujourd'hui ces corrections. |
| **Sécurité** | La plateforme stocke des données personnelles et des documents d'entreprise, avec 4 rôles (visiteur, client, comptable, admin). Le code montre des défauts concrets : des routes publiques renvoient l'entité utilisateur avec le hash du mot de passe, 13 routes de modification n'ont aucun contrôle d'autorisation sur la ressource, et un code d'inscription comptable est écrit en dur. Le questionnaire v0 le confirme du côté utilisateur : confiance pour conserver les documents de l'entreprise de 2,5 / 4 en moyenne, aucun répondant « tout à fait d'accord ». |

---

## 2. Modèle de qualité du produit : Maintenabilité

| ID | Sous-caractéristique | Métriques | Outil | Seuil v1 |
|---|---|---|---|---|
| M1 | Modularité | Nombre de classes qui violent la règle de couplage S1200 (à activer dans le profil SonarQube) ; CBO (suivi) ; nombre de classes de plus de 500 lignes non vides | SonarQube, CK, script de comptage | S1200 : −50 % par rapport à v0 (*provisoire*) ; ≤ 1 classe de plus de 500 lignes non vides (2 à v0) |
| M2 | Modifiabilité | % de lignes dupliquées (API + client) ; nombre de blocs `try/catch` des contrôleurs dont le seul rôle est de traduire une exception en réponse HTTP | SonarQube, script de comptage | −30 % de duplication par rapport à v0 (*provisoire*) et < 3 % sur le nouveau code ; ≤ 10 blocs de ce type (104 blocs `try` à v0, classés en Measure) |
| M3 | Analysabilité | Nombre de sorties de diagnostic non structurées : `System.out` (S106), `printStackTrace` (S1148), `console.log` ; méthodes à complexité cognitive > 15 (S3776) | SonarQube, ESLint `no-console` / script de comptage | 0 dans l'API (24 à v0), ≤ 10 dans le client (167 à v0) ; 0 nouvelle méthode S3776 |
| M4 | Modifiabilité | Dette technique (jours) ; nombre de code smells ; nombre de `any` en TypeScript | SonarQube, script de comptage | −30 % pour chacune des trois métriques, mesurées séparément, par rapport à v0 (*provisoire*) |
| M5 | Testabilité | Couverture de lignes du package `services` (hors `ReservationServiceImpl`) ; nombre de tests qui passent | JaCoCo, JUnit | ≥ 30 % ; au moins 5 tests unitaires et 2 d'intégration, 100 % de réussite |

**Justifications**

- **M1 Modularité.** Le problème tient presque entièrement dans `DomiAffaireServiceImpl`, qui gère comptes, blogs, FAQ, packs, contrats, fichiers et chat. Le découper par domaine suffit à réduire les violations. `AdminController` (592 lignes non vides) reste la seule classe tolérée au-dessus de 500 lignes. S1200 n'est pas active dans le profil par défaut « Sonar way » : le −50 % sera converti en nombre de classes après la mesure v0. Le CBO est suivi sans seuil.
- **M2 Modifiabilité.** Le même schéma (appel du service, exception, message construit à la main) est recopié dans tous les contrôleurs. La classe `ApplicationExceptionHandler` existe déjà (un seul handler) : y centraliser les exceptions supprime ces copies. Seuls ces blocs de traduction sont comptés : un `try` légitime (par exemple la gestion d'une erreur de lecture de fichier qui demande un traitement propre) n'est pas un défaut. Le format des réponses (`{"message": …}`) lu par le client Angular doit rester identique, ce que vérifient les tests d'intégration (M5). Le seuil de < 3 % sur le nouveau code est la valeur par défaut du Quality Gate SonarQube ; le −30 % est un objectif d'équipe, car ISO 5055 ne fixe pas de pourcentage de duplication.
- **M3 Analysabilité.** Le diagnostic des pannes est le problème visible à la lecture : l'API contient 20 `System.out.println`, 4 `printStackTrace` et seulement 5 appels de log ; le client contient 167 `console.log`. SonarQube ne signale pas `console.log` par défaut : il est compté par ESLint (`no-console`) ou par le script de comptage. La complexité des méthodes n'a pas encore été mesurée (SonarQube, CK en Measure).
- **M4 Modifiabilité.** Toute modification d'un domaine touche la même classe géante. Côté client, les types `any` empêchent le compilateur de détecter les erreurs : 405 occurrences à v0 avec la commande `grep -rEo ':\s*any\b|<any>|as any|any\[\]' --include=*.ts src | wc -l`, qui sera reprise telle quelle en v1. Les −30 % sont un objectif d'équipe *provisoire*, à confirmer par le Pareto de la phase Analyze.
- **M5 Testabilité.** On part de 0 test. L'énoncé impose au minimum 5 tests unitaires et 2 tests d'intégration. Viser 30 % est réaliste, car le seul `DomiAffaireServiceImpl` fait 1 397 lignes non vides et dépend de 14 repositories à simuler ; l'énoncé préfère une couverture honnête sur le code critique à un chiffre gonflé par des tests vides. Le package `services` porte la logique métier ; les contrôleurs sont couverts par les tests d'intégration (M2, S1, S2). `ReservationServiceImpl` est exclu : il n'est appelé par aucun écran du client web (hors périmètre). Ce périmètre est fixé dès Define, appliqué de la même façon dans JaCoCo et SonarQube (`sonar.coverage.exclusions`), et ne sera pas modifié après Measure.

---

## 3. Modèle de qualité du produit : Sécurité

| ID | Sous-caractéristique | Métriques | Outil | Seuil v1 |
|---|---|---|---|---|
| S1 | Confidentialité | Lectures interdites refusées / liste L1 (4 cas) ; vulnérabilités et security hotspots | JUnit + MockMvc, SonarQube | 4 / 4 ; 0 vulnérabilité critique ; 100 % des security hotspots examinés |
| S2 | Intégrité | Modifications interdites refusées / liste L2 (4 cas) ; routes de modification sans contrôle d'autorisation adapté | JUnit + MockMvc | 4 / 4 ; 0 route sur 13 |
| S3 | Authenticité | Nombre de secrets ou d'identifiants écrits en dur, dans le code et dans l'historique Git ; inscriptions privilégiées (comptable) sans code valide refusées ; jetons JWT invalides ou expirés refusés | Gitleaks (+ règle personnalisée), SonarQube, JUnit + MockMvc | 0 ; 100 % des refus |
| S4 | Résistance | Vulnérabilités critiques et élevées des dépendances, classées en : corrigeables sans mise à jour majeure / exigeant une mise à jour majeure / sans correctif ; usages actifs de `bypassSecurityTrustHtml` | `npm audit`, OWASP Dependency-Check ou Trivy, SonarQube | 0 critique corrigeable sans mise à jour majeure ; toute critique ou élevée restante documentée et justifiée ; −50 % d'élevées (*provisoire*) ; 0 `bypassSecurityTrustHtml` (2 actifs à v0) |

**Liste L1 (S1)**
1. `GET /api/auth/clients` sans jeton doit être refusé.
2. `GET /api/auth/{email}` sans jeton doit être refusé.
3. `GET /api/clients/{email}` sur un autre client doit être refusé.
4. Aucune réponse ne doit contenir le hash du mot de passe.

**Liste L2 (S2) : un utilisateur agit sur la ressource d'un autre**
1. `DELETE /api/users/delete/{email}`
2. `PUT /api/clients/update-profile/{id}`
3. `DELETE /api/clients/consultion-request/{id}`
4. `POST /api/clients/domiciliation-requests/response-client/accept/{id}`

L2 regroupe les 4 cas les plus graves, testés en premier. Le seuil « 0 sur 13 » porte sur l'ensemble des routes de modification à identifiant : client (`update-profile`, `change-password`, `consultion-request`, `domiciliation-request`, `response-client/accept`, `response-client/reject`), comptable (`update-profile`, `consultation-requests/accept`, `consultation-requests/reject`, `change-password`, `PUT` et `DELETE blogs/{id}`), utilisateur (`delete/{email}`). Chacune reçoit un test de refus.

**Justifications**

- **S1 Confidentialité.** `/api/auth/**` est en `permitAll`. Les routes `/api/auth/clients` et `/api/auth/{email}` renvoient l'entité `User` entière. Le champ `pwd` n'a pas de `@JsonIgnore`, et `getPassword()` (hérité de `UserDetails`) l'expose aussi sous le nom `password` : la correction passe par un DTO, pas par une seule annotation. Ces deux routes ne sont pas appelées par le client web. Une seule fuite suffit, d'où le seuil de 100 %.
- **S2 Intégrité.** Pour ces 13 routes, ni le contrôleur ni le service ne compare l'utilisateur connecté au propriétaire de la ressource : un client ou un comptable peut, par exemple, supprimer n'importe quel compte. Le contrôle ajouté respecte les règles métier existantes : propriétaire de la ressource, ou rôle autorisé quand la règle métier le prévoit (un comptable traite une demande de consultation). Les deux routes `change-password` exigent déjà l'ancien mot de passe, mais restent dans les 13.
- **S3 Authenticité.** L'énoncé interdit tout secret en clair. Le code comptable `"abcd"` (`AuthServiceImpl.java:46`) permet à n'importe qui de créer un compte comptable. Les règles par défaut de Gitleaks ne détectent pas ce type de valeur : une règle personnalisée est ajoutée, et un test vérifie qu'une inscription comptable sans code valide est refusée. La signature et l'expiration des JWT sont déjà vérifiées à v0 (`JwtUtil`) : les tests de jetons invalides ou expirés sont des tests de non-régression, pas un gain avant/après.
- **S4 Résistance.** Le nombre de vulnérabilités sera mesuré en Measure ; il n'est pas encore connu. Les critiques sont traitées en priorité. Une mise à jour majeure d'Angular n'est faite que si elle est démontrée nécessaire et faisable ; sinon la vulnérabilité est documentée, évaluée et justifiée, jamais retirée en silence. Le `pom.xml` contient deux versions de jjwt (0.9.1 et 0.11.5). Les 2 `bypassSecurityTrustHtml` actifs (6 autres sont en commentaire) contournent l'assainissement automatique d'Angular.

**Mesure ISO 5055 :** nombre d'occurrences des faiblesses CWE listées par ISO/IEC 5055:2021, pour la Maintenabilité et la Sécurité. ISO 5055 ne classe pas les faiblesses par gravité ; la gravité (bloquante, critique…) est une classification de SonarQube. Mécanisme prévu, pas encore implémenté : un script `sonarqube-iso5055` qui associe chaque règle SonarQube à ISO 5055 par son étiquette CWE ; seules les règles dont le CWE figure dans ISO 5055 sont comptées, et la part des CWE non couverte par SonarQube est signalée. Seuils *provisoires* : −50 % en Maintenabilité et en Sécurité par rapport à v0, et 0 faiblesse de sécurité ISO 5055 classée critique ou bloquante par SonarQube.

---

## 4. Modèle de qualité à l'utilisation

Mesuré sur l'application qui tourne (staging). Norme : ISO/IEC 25019:2023. Les trois mesures portent sur la sous-caractéristique **Utilisabilité** de la caractéristique **Bénéfice** (*beneficialness*), définie par l'efficacité, l'efficience et la satisfaction.

| ID | Caractéristique | Mesure | Outil | Seuil | Pourquoi |
|---|---|---|---|---|---|
| U1 | Bénéfice — utilisabilité (efficacité) | % de tâches réussies sans aide | Session de test + formulaire | ≥ 80 % (non-régression : 91 % à v0) | Les utilisateurs doivent pouvoir faire seuls leurs tâches principales (inscription, dépôt et suivi d'une demande de domiciliation). 80 % est un objectif d'équipe, proche du taux moyen de réussite publié dans les études d'utilisabilité (environ 78 %, Sauro). À v0 : 32 tâches réussies sur 35 essayées (91 %), dont 24 sans aucune difficulté (69 %) ; les deux chiffres sont publiés. Le seuil est déjà atteint à v0 : U1 vérifie que les actions ne dégradent pas l'usage. |
| U2 | Bénéfice — utilisabilité (efficience) | Temps médian pour déposer une demande de domiciliation | Chronomètre / formulaire | Non-régression : médiane v1 ≤ médiane v0 + écart interquartile des temps v0 (v0 : à mesurer lors d'une session chronométrée complémentaire, le temps n'ayant pas été relevé pendant la première campagne) | Les actions prévues ne visent pas l'interface : on vérifie qu'elles ne la dégradent pas. Conditions comparables : même scénario, mêmes documents fictifs, même environnement Docker (v0 construite depuis son tag comme v1). Testeurs différents mais de profil comparable, car les mêmes testeurs iraient plus vite la seconde fois (effet d'apprentissage). La tolérance n'est pas fixée au hasard : c'est la dispersion mesurée en v0. |
| U3 | Bénéfice — utilisabilité (satisfaction) | Score de satisfaction (sur 100) : 4 énoncés adaptés du SUS (items 1, 4, 9 et 2) | Google Forms (échelle de 1 à 4) | Non-régression : moyenne v1 ≥ moyenne v0 − erreur type v0 (v0 : moyenne 57, écart type 29, n = 8, soit ≥ 47) ; résultat publié avec n, moyenne, médiane, minimum et maximum | Énoncés 1 et 3 : réponse − 1 ; énoncés 2 et 4 : 4 − réponse ; somme ÷ 12 × 100. Ce n'est pas un SUS standard : le score n'est pas comparé à la référence de 68. Comme pour U2, les actions prévues ne visent pas l'interface : on vérifie qu'elles ne la dégradent pas. Avec 8 répondants et des scores dispersés (8 à 92), un seuil strict « v1 ≥ v0 » échouerait par simple hasard ; la tolérance est l'erreur type mesurée en v0. |
