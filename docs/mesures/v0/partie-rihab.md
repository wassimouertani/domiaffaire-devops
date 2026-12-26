# Phase Measure : partie de Rihab Gharbi (M1, M2, orientée objet CK, défaut)

Cette page sert au chapitre Measure du rapport et au tableau `docs/mesures/v0/README.md`.
Version mesurée : tag `v0-baseline` (commit `84216f3`). Rien n'a changé dans le code de l'application.

Détails et fichiers bruts :

- M1 et M2 : `sonarqube/rapport-m1-m2.md` (+ exports JSON et profils XML)
- Orientée objet : `oo/rapport-ck.md` (+ `class.csv`, `method.csv`)
- Défaut : `defauts/bouton-consultations.md`

Pour tout refaire : `bash scripts/analyse-rihab.sh` (les sorties vont dans `analyse-sortie/rihab/`, à comparer avec ce dossier).

## Lignes pour le tableau du README

| Métrique | Type | Valeur v0 | Outil | Commande | Ce que ça veut dire | Responsable |
|---|---|---|---|---|---|---|
| M1 Classes couplées à plus de 20 classes (S1200) | Mesure du contrat ISO 25010 (Modularité) | **4 classes** (seuil v1 : 0) | SonarQube 26.10.0.133078, profil DomiAffaire | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S1200` | `DomiAffaireServiceImpl` dépend de 65 classes : un changement ailleurs peut l'obliger à changer | Rihab |
| M1 Fichiers de plus de 750 lignes (S104) | Mesure du contrat ISO 25010 (Modularité) | **1 fichier** (seuil v1 : 0) ; client : 0 fichier TS > 1000 lignes | SonarQube 26.10.0.133078 | `api/issues/search?componentKeys=domiaffaire-api-v0&rules=java:S104` | `DomiAffaireServiceImpl` : 1 396 lignes de code et 14 repositories, elle gère trop de sujets | Rihab |
| M1 Classes avec plus de 7 niveaux d'héritage (DIT) | Mesure du contrat ISO 25010 (Modularité) | **0 classe** (seuil v1 : 0) ; DIT max = 3 | CK, commit 8a1ef91 | `java -jar ck-0.7.1-SNAPSHOT-jar-with-dependencies.jar ../v0/api/src/main/java false 0 false docs/mesures/v0/oo/` | L'héritage n'est pas un problème : le seuil est déjà atteint | Rihab |
| M2 Lignes dupliquées | Mesure du contrat ISO 25010 (Réutilisabilité) | API **8,8 %** ; client **10,0 %** (tout le code) | SonarQube 26.10.0.133078 | `api/measures/component?metricKeys=duplicated_lines_density,…` | 80 % des copies de l'API sont dans 4 contrôleurs : le même `try/catch` est répété. Seuil v1 : ≤ 3 % sur le nouveau code | Rihab |
| OO Couplage moyen / max (CBO) | Famille orientée objet | moyenne 6,34 ; max 78 | CK, commit 8a1ef91 | même commande CK | La plupart des classes sont petites ; une seule classe concentre le couplage | Rihab |
| OO Complexité moyenne / max (WMC) | Famille orientée objet | moyenne 6,50 ; max 206 | CK | même commande CK | Max dans `DomiAffaireServiceImpl`, puis `AdminController` (157) | Rihab |
| OO Taille moyenne / max (LOC) | Famille orientée objet | moyenne 29,81 ; max 1 179 | CK | même commande CK | Même classe en tête que pour S104 | Rihab |
| Défaut « bouton sans effet dans la liste des consultations » | Défaut à reproduire | **Confirmé** : Print, Filters et Search sans effet | v0 locale, Chrome + console | étapes dans `defauts/bouton-consultations.md` | Aucune méthode Angular derrière ces 3 commandes ; même code dans les 4 pages de la liste | Rihab |

## Texte pour le chapitre Measure

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, dans un dossier à part (`git worktree`). Je n'ai rien changé dans le code. Avant toute analyse, j'ai créé dans SonarQube 26.10 un profil `DomiAffaire` pour Java et pour TypeScript, copié de « Sonar way comprehensive » : « Sonar way » n'existe plus dans cette version, et la documentation SonarSource dit que « comprehensive » le remplace. J'y ai activé S1200, S104 et S1541 (seuil 20), puis je l'ai exporté (Java 621 règles, TypeScript 442). Les deux profils sont des copies figées : la v1 sera mesurée avec les mêmes règles. Pour la famille orientée objet, j'ai utilisé CK, qui calcule les métriques de Chidamber et Kemerer à partir du code source, sans le compiler.

**Résultats.**

- M1 : 4 classes couplées à plus de 20 classes et 1 fichier de plus de 750 lignes. Les deux pointent vers la même classe, `DomiAffaireServiceImpl` (65 dépendances, 1 396 lignes de code, 14 repositories). DIT > 7 : 0 classe.
- M2 : 8,8 % de lignes dupliquées dans l'API, 10,0 % dans le client. Dans l'API, la même gestion d'erreur est copiée dans les contrôleurs au lieu d'être dans `ApplicationExceptionHandler`, qui existe déjà mais ne gère qu'une seule exception.
- CK : `DomiAffaireServiceImpl` est première pour la taille, le couplage, la complexité et la réponse (LOC 1 179, CBO 78, WMC 206, RFC 278). Les autres classes sont petites (médiane de CBO = 3).
- Défaut : confirmé. Dans la liste des consultations du comptable, Print, Filters et Search ne font rien, car le code n'a aucune méthode derrière ces commandes.

**Limites.**

- S1200 n'existe pas pour TypeScript ; pour S104 en TypeScript, la valeur par défaut (1000) est gardée, car le seuil de 750 du contrat porte sur le Java.
- Le seuil de M2 (≤ 3 %) porte sur le nouveau code. En v0, il n'y a pas de nouveau code : la valeur publiée est celle de tout le code, comme point de départ.
- Le client contient des bibliothèques JavaScript copiées dans `src/assets/js/` : elles comptent pour 1 556 des 5 838 lignes dupliquées.
- CK et SonarQube ne comptent pas le couplage pareil : 8 classes avec CBO > 20 pour CK, 4 pour la règle S1200. La valeur du contrat est celle de SonarQube.
- Mon profil TypeScript a une règle de plus que celui d'Ines (442 contre 441) : typescript:S106 (`console.log`), qui n'est pas dans la liste de l'étape 5.5. Elle ne change aucune valeur de M1 ni de M2 (S1200, S104, DIT et duplications) ; elle ajoute seulement des issues au total d'issues du client, donné comme contexte.
- La règle S1148 citée pour M3 n'existe pas dans SonarQube 26.10 ; `printStackTrace()` y est signalé par java:S4507.
- `npm ci` échoue sur v0 (conflit `@tinymce/tinymce-angular@8.0.0` / Angular 15) : il faut `npm ci --legacy-peer-deps`.
