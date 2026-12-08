# Phase Measure : partie d'Ines Cherif (M5, S2, S1, ISO 5055)

Cette page sert au chapitre Measure du rapport et au tableau `docs/mesures/v0/README.md`.
Version mesurée : tag `v0-baseline` (commit `84216f3`). Rien n'a changé dans le code de l'application.

Détails et fichiers bruts :
- M5 : `tests/m5-v0.md`
- S2 : `securite-tests/s2/s2-v0.md`
- S1 : `securite-tests/s1/s1-v0.md`
- ISO 5055 : `iso5055/iso5055-v0.md`

Les tests sont sur la branche `test/mesure-v0-ines`. Pour tout refaire : `bash scripts/analyse-ines.sh`. À la fin,
le script compare chaque chiffre avec les fichiers de ce dossier et écrit « identique » ou « DIFFÉRENT ».

## Lignes pour le tableau du README

| Métrique | Type | Valeur v0 | Outil | Commande | Ce que ça veut dire | Responsable |
|---|---|---|---|---|---|---|
| M5 Nombre de tests (et en échec) | Mesure du contrat ISO 25010 (Testabilité) | **0 test** | Maven Surefire 3.0.0 | `cd api && ./mvnw -B test` sur le commit `04b07b9` (outillage seul) | Rien n'est vérifié automatiquement : chaque changement se teste à la main | Ines |
| M5 Couverture du package `services` | Mesure du contrat ISO 25010 (Testabilité) | **0 %** (1 202 lignes sur 1 202 non testées) ; SonarQube : 0,0 % | JaCoCo 0.8.11 ; SonarQube 26.10 | même commit : `java -javaagent:<agent JaCoCo 0.8.11>=destfile=target/jacoco.exec -version` puis `./mvnw -B jacoco:report` (0 test : pas de rapport sans cela, voir `tests/m5-v0.md`) | Aucune ligne de la logique métier n'est testée. Seuil v1 : 60 % | Ines |
| M5 Couverture du nouveau code | Mesure du contrat ISO 25010 (Testabilité) | **pas de valeur** (première analyse) | SonarQube 26.10 | analyse de l'étape 5.5 (case « Coverage on New Code ») | Se mesurera sur le code de la phase Improve. Seuil v1 : 80 % | Ines |
| S2 Routes qui refusent de modifier les données d'un autre | Mesure du contrat ISO 25010 (Intégrité), par tests | **0 / 13** | JUnit 5 + Spring Boot Test + Testcontainers 1.18.3 | `cd api && ./mvnw -B test` sur `test/mesure-v0-ines` (classe `S2IntegriteTest` ; témoin `TemoinSecuriteTest`) | Un client peut supprimer le compte d'un autre client. Seul le rôle est vérifié | Ines |
| S1 Lectures interdites refusées (liste L1) | Mesure du contrat ISO 25010 (Confidentialité), par tests | **0 / 4** | idem | `cd api && ./mvnw -B test` (classe `S1ConfidentialiteTest`) | Sans compte, on lit tous les utilisateurs avec le hash de leur mot de passe | Ines |
| S1 Vulnérabilités et note de sécurité | Mesure du contrat ISO 25010 (Confidentialité), par SonarQube | API **4**, note **D** ; client **6**, note **E** | SonarQube 26.10.0.133078 | `curl -u "$SONAR_TOKEN:" "http://localhost:9000/api/measures/component?component=domiaffaire-api-v0&metricKeys=vulnerabilities,security_rating,security_hotspots,security_hotspots_reviewed,security_review_rating,ncloc"` (même chose avec `domiaffaire-web-v0`) | La pire : 2 BLOCKER côté client (`bypassSecurityTrustHtml`) | Ines |
| S1 Hotspots et % revus | Mesure du contrat ISO 25010 (Confidentialité), par SonarQube | **0** hotspot ; % **non calculé** | SonarQube 26.10 | idem | Les hotspots sont dépréciés dans SonarQube 26.10 (0 règle de ce type) : ce seuil ne se mesure plus | Ines |
| ISO 5055 Sécurité | Famille ISO 5055 | API **2** (0,36 par 1 000 lignes) ; client **17** (0,46) | `sonarqube-iso5055` eeeb61f + SonarQube 26.10 | `python iso5055_report.py --project domiaffaire-api-v0 --details --json iso5055-api-v0.json` puis `python scripts/iso5055_compter.py --outil iso5055-api-v0.json --cwes iso5055-cwes.json` (même chose avec `domiaffaire-web-v0`) | Client : 15 fonctions dépassées (CWE-477) + 2 failles XSS (CWE-79). Seuil v1 : 0 nouveau | Ines |
| ISO 5055 Maintenabilité | Famille ISO 5055 | API **2** ; client **0** | idem | idem | 0 ne veut pas dire propre : SonarQube a peu de règles pour ces CWE (5 et 4 sur 29) | Ines |
| ISO 5055 Fiabilité et Performance (info) | Famille ISO 5055 | API **45** (8,06) et **0** ; client 0 et 0 | idem | idem | 45 endroits où l'API peut planter sur une valeur `null` (CWE-476). Hors contrat | Ines |

Les chiffres ISO comptent chaque problème une seule fois. L'outil affiche un peu autre chose (4 et 4 pour l'API) à
cause de deux erreurs de comptage, expliquées dans `iso5055/iso5055-v0.md`. On n'a pas changé l'outil : la valeur
retenue est calculée à côté par `scripts/iso5055_compter.py` (fichiers `iso5055/*-retenu.json`).

## Texte pour le chapitre Measure

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`. Je n'ai rien changé dans le code de
l'application. J'ai seulement ajouté l'outillage de test dans `pom.xml` (commit `04b07b9`), et j'ai mesuré M5 sur ce
commit, avant d'écrire le moindre test.

Pour S1 et S2, j'ai écrit des tests de caractérisation (M. Feathers, *Working Effectively with Legacy Code*, 2004).
Un test de caractérisation note ce que le code fait aujourd'hui, pour voir tout de suite s'il change plus tard. Le
scénario vient du guide de test de l'OWASP : deux comptes du même rôle, et A essaie d'agir sur l'objet de B. J'ai
écrit avant de lancer les tests ce que veut dire « refusé » : un code 401, 403 ou 404, **et** l'objet de B pas
modifié dans la base. Le premier passage a noté les résultats, le deuxième les a bloqués dans les tests. Le build
reste vert. En phase Improve, on inversera les tests pour qu'ils exigent un refus. Un test témoin vérifie aussi que
la sécurité Spring marche pendant les tests : sans jeton, ou avec le mauvais rôle, la requête est bien refusée (403).

**Résultats.**
- M5 : 0 test et 0 % de couverture, dans JaCoCo comme dans SonarQube.
- S2 : 0 route refusée sur 13.
- S1 : 0 cas respecté sur 4. Le hash du mot de passe sort sur les 5 routes qui renvoient un utilisateur, et deux
  d'entre elles marchent sans se connecter.
- ISO 5055 : Sécurité 2 (API) et 17 (client), Maintenabilité 2 et 0.

**Limites.**
- SonarQube n'est pas un outil de mesure ISO 5055. Il voit seulement les CWE pour lesquels il a une règle (27 des
  137 CWE de la norme pour nos langages). Donc 0 veut souvent dire « pas vérifié ».
- La densité est donnée par 1 000 lignes de code, parce que la norme utilise des points de fonction automatisés
  (annexe C.1) qu'on ne peut pas calculer.
- SonarQube et ISO ne rangent pas les problèmes pareil : les 15 CWE-477 sont de la « Maintenabilité » pour
  SonarQube, mais de la « Sécurité » pour ISO.
- Les hotspots de sécurité sont dépréciés dans SonarQube 26.10 (aucune règle de ce type, bannière sur la page).
  Le seuil « 100 % des hotspots revus » du contrat ne peut donc plus être mesuré tel quel.

## Points à dire à l'équipe

- `java:S1148` n'existe pas dans SonarQube 26.10. `printStackTrace` est contrôlé par `java:S4507`, déjà actif.
- Les hotspots ne se mesurent plus (voir plus haut). Proposition : garder « 0 vulnérabilité (note A) ».
- `npm ci` dans `node:18` échoue sans `--legacy-peer-deps` (`@tinymce/tinymce-angular` 8 demande Angular 16).
- Testcontainers et Docker Desktop récent : fichier `~/.docker-java.properties` avec `api.version=1.44` sur le poste.
- Pour S3 (Wassim) : un jeton mal formé fait sortir une erreur du filtre JWT au lieu d'une réponse 401.
