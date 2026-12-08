# Chapitre Measure — mesure de la version v0

## 1. Objectif et règles communes

La phase Measure donne la **valeur de départ** de chaque mesure du contrat de qualité (`docs/contrat-qualite.md`) sur
le tag `v0-baseline` (commit `84216f3`). Ces valeurs seront comparées avec celles de `v1-final` dans
`docs/tableau-de-bord.md`. Aucune ligne du code de l'application n'a été corrigée avant ou pendant la mesure : les
défauts connus sont mesurés, puis corrigés en phase Improve.

Règles suivies par toute l'équipe :
- **Même code** : `v0-baseline`, dans un dossier à part (`git worktree`, `git archive`) ou pris au tag par Docker.
- **Mêmes outils, versions fixées** : SonarQube Community Build 26.10.0.133078 avec le profil d'équipe `DomiAffaire`
  (*Sonar way comprehensive* + S1200, S104, S1541, exporté avant la première analyse), MongoDB 6.0, et les versions
  d'outils écrites dans chaque rapport.
- **Répétabilité** : chaque membre a écrit un script `scripts/analyse-<nom>.sh`. La commande
  `docker compose run --rm analyse` lance tous les scripts dans un conteneur où les outils ont une version fixe ;
  chaque script compare ses chiffres avec les fichiers de `docs/mesures/v0/` et écrit « identique » ou « DIFFÉRENT ».
- **Un responsable par mesure** ; la synthèse et le tableau complet sont dans `docs/mesures/v0/README.md`.

En plus des mesures du contrat, l'énoncé demande trois familles de métriques : **ISO 5055** (Ines), **orientée objet**
(Rihab), **web** (Firas), ainsi que les **métriques DORA** (Wassim). Chaque membre a aussi reproduit un défaut signalé
par les testeurs du questionnaire.

## 2. Partie d'Ines Cherif — M5 Testabilité, S1 Confidentialité, S2 Intégrité, ISO 5055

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
- Les hotspots de sécurité sont dépréciés dans SonarQube 26.10. Le seuil « 100 % des hotspots revus » du contrat ne
  peut donc plus être mesuré tel quel.

Détails : `tests/m5-v0.md`, `securite-tests/s1/s1-v0.md`, `securite-tests/s2/s2-v0.md`, `iso5055/iso5055-v0.md`.

## 3. Partie de Rihab Gharbi — M1 Modularité, M2 Réutilisabilité, famille orientée objet

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, dans un dossier à part (`git worktree`). Je
n'ai rien changé dans le code. Avant toute analyse, j'ai créé dans SonarQube 26.10 un profil `DomiAffaire` pour Java et
pour TypeScript, copié de « Sonar way comprehensive » : « Sonar way » n'existe plus dans cette version, et la
documentation SonarSource dit que « comprehensive » le remplace. J'y ai activé S1200, S104 et S1541 (seuil 20), puis
je l'ai exporté (Java 621 règles, TypeScript 442). Les deux profils sont des copies figées : la v1 sera mesurée avec
les mêmes règles. Pour la famille orientée objet, j'ai utilisé CK, qui calcule les métriques de Chidamber et Kemerer à
partir du code source, sans le compiler.

**Résultats.**
- M1 : 4 classes couplées à plus de 20 classes et 1 fichier de plus de 750 lignes. Les deux pointent vers la même
  classe, `DomiAffaireServiceImpl` (65 dépendances, 1 396 lignes de code, 14 repositories). DIT > 7 : 0 classe.
- M2 : 8,8 % de lignes dupliquées dans l'API, 10,0 % dans le client. Dans l'API, la même gestion d'erreur est copiée
  dans les contrôleurs au lieu d'être dans `ApplicationExceptionHandler`, qui existe déjà mais ne gère qu'une seule
  exception.
- CK : `DomiAffaireServiceImpl` est première pour la taille, le couplage, la complexité et la réponse (LOC 1 179,
  CBO 78, WMC 206, RFC 278). Les autres classes sont petites (médiane de CBO = 3).
- Défaut : confirmé. Dans la liste des consultations du comptable, Print, Filters et Search ne font rien, car le code
  n'a aucune méthode derrière ces commandes.

**Limites.**
- S1200 n'existe pas pour TypeScript ; pour S104 en TypeScript, la valeur par défaut (1000) est gardée, car le seuil
  de 750 du contrat porte sur le Java.
- Le seuil de M2 (≤ 3 %) porte sur le nouveau code. En v0, il n'y a pas de nouveau code : la valeur publiée est celle
  de tout le code, comme point de départ.
- Le client contient des bibliothèques JavaScript copiées dans `src/assets/js/` : elles comptent pour 1 556 des
  5 838 lignes dupliquées.
- CK et SonarQube ne comptent pas le couplage pareil : 8 classes avec CBO > 20 pour CK, 4 pour la règle S1200. La
  valeur du contrat est celle de SonarQube.

Détails : `sonarqube/rapport-m1-m2.md`, `oo/rapport-ck.md`, `defauts/bouton-consultations.md`.

## 4. Partie de Firas Chabouh — M3 Analysabilité, M4 Modifiabilité, famille web

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, dans un dossier à part (`git worktree`). Je
n'ai rien changé dans le code. Pour M3 et M4, j'ai utilisé SonarQube 26.10 avec le profil d'équipe `DomiAffaire`,
créé et exporté avant les analyses, puis lu les résultats par l'API web de SonarQube. Pour le client, j'ai ajouté un
ESLint de mesure, hors du code de l'application (`outils/eslint-mesure/`), avec seulement les deux règles du contrat
(`no-console` et `no-explicit-any`) et la même version de TypeScript que le client (4.9.5). Pour la famille web,
j'ai mesuré 5 pages (accueil, inscription, demande de domiciliation, blog, espace client) avec Lighthouse et axe. Le
client garde la session dans `sessionStorage`, propre à chaque onglet : j'ai donc écrit un petit script qui se
connecte comme le client, puis mesure dans le même onglet. Les réglages (desktop, 1 passage, cache chaud,
`ng serve`) sont écrits pour être repris à l'identique en v1.

**Résultats.**
- M3 : 5 `System.out` et 2 `printStackTrace` dans l'API, 152 appels `console.*` dans le client (142 `console.log`
  et 10 `console.error`), 1 méthode de complexité cognitive > 15 de chaque côté, 0 méthode de complexité
  cyclomatique > 20.
- M4 : ratio de dette 2,9 % pour l'API et 0,2 % pour le client (note A), 405 `any` dans le client.
- Web : l'accueil a la plus mauvaise performance (28 : la mise en page bouge beaucoup pendant le chargement) ;
  chaque page a au moins une violation d'accessibilité critique, et aucune n'a de `<h1>` ni de `<main>`.
- Build de production : il échoue, car 3 fichiers CSS de composant dépassent 4 kB (jusqu'à 87,74 kB).
- Défaut : confirmé en partie. La page du blog est blanche quand il n'y a aucun article ou quand l'API répond 404,
  car le code n'affiche ni liste vide ni message d'erreur. Le chargement sans fin n'est pas reproduit.

**Limites.**
- Le contrat donne 24 (S106 + S1148) et 167 (`console.log`) : ces nombres viennent d'un `grep` qui compte aussi les
  lignes en commentaire. Les outils ne comptent que le code actif (7 et 142). Et 152 n'est pas un nombre de
  `console.log` : la règle `no-console` compte tous les appels à `console`.
- La règle S1148 n'existe pas dans SonarQube 26.10 : `printStackTrace()` est signalé par java:S4507.
- La note A du client ne veut pas dire que le client est facile à modifier : son nombre de lignes est gonflé par des
  fichiers CSS copiés, et 405 `any` échappent au contrôle des types.
- Le seuil `any` porte sur le code nouveau ou modifié : à v0, 405 est le point de départ, sur tout le client.
- Lighthouse : 1 seul passage par page, cache chaud, `ng serve` (le build de production échoue) ; les scores peuvent
  varier de quelques points d'un passage à l'autre.
- Sans compte admin, la base ne contient aucun blog : le défaut n'a pas été observé avec des articles.

Détails : `web/m3-m4-v0.md`, `web/web-v0.md`, `defauts/blog.md`.

## 5. Partie de Wassim Ouertani — S3 Authenticité, S4 Résistance, DORA, environnement de mesure

**Comment j'ai mesuré.** Toutes mes mesures portent sur `v0-baseline`, sans changer le code de l'application. Pour
SonarQube, j'ai utilisé le profil d'équipe `DomiAffaire` dans SonarQube 26.10, exporté dans
`securite/sonarqube-profil/`. Comme SonarQube ne trouve pas le code comptable écrit en dur (valeur courte, sans forme
de clé), j'ai ajouté Gitleaks avec une règle dédiée, gardée pour v1 et pour la CI. Pour les deux contrôles
d'authenticité, j'ai écrit un script qui envoie des requêtes à l'API lancée : il **constate** la réponse de v0
(accepté ou refusé), avec des cas de contrôle pour vérifier que le test lui-même fonctionne (sans jeton : refusé ;
jeton valide : accepté). Pour les dépendances, j'ai pris `npm audit` pour le client et un seul outil pour l'API
(Trivy), gardé pour v1 avec la même version. Le critère du contrat est le score CVSS v3 ≥ 9, pas le niveau « critique »
des outils. Pour DORA, le dépôt ne contient qu'un commit : les valeurs sont estimées à partir du témoignage du
développeur du PFE. Enfin, j'ai préparé l'environnement Docker de mesure (`compose.yaml` : API, client, MongoDB 6.0,
construits depuis le tag `v0-baseline`) et le service `analyse`, qui refait les mesures de chaque membre avec des
outils à version fixe.

**Résultats.**
- S3 : 1 secret écrit en dur (seuil 0, non atteint) ; contrôles d'authenticité 2 / 2 et 3 / 3 (seuils atteints).
- S4 : 22 vulnérabilités CVSS ≥ 9 avec un correctif publié depuis plus d'un mois, 360 vulnérabilités sans
  délai écrit, 2 appels actifs à `bypassSecurityTrustHtml` (seuils non atteints).
- DORA : ≈ 1 déploiement par mois, délai médian ≈ 2 semaines, 25 % d'échec, rétablissement < 1 h (estimations ; niveaux DORA 2024 : faible, moyen, entre élevé et faible, élite).
- Défaut de la demande de domiciliation confirmé, avec deux causes : règle du CIN différente entre le client et
  l'API, et fichier de plus de 10 Mo envoyé sans contrôle, avec un message d'erreur incompréhensible.

**Limites.**
- Les tests S3 sont des requêtes HTTP sur l'application lancée, faites une fois ; les tests automatisés viennent en
  Improve.
- Trivy donne la date de publication de la CVE, pas celle de la version corrigée ; `npm audit` ne donne aucune date.
- `npm audit` et Trivy dépendent de la base de vulnérabilités du jour : en v1, noter la date et comparer avec prudence.
- `npm audit` compte aussi les outils de build, qui ne sont pas livrés en production.
- Les valeurs DORA v0 sont déclaratives (une source, de mémoire, 4 déploiements) ; les valeurs v1 viendront de traces
  (GitHub Actions, déploiements staging).

Détails : `securite/S3-authenticite-v0.md`, `securite/S4-resistance-v0.md`, `dora.md`,
`defauts/defaut-envoi-domiciliation-v0.md`.

## 6. Bilan de la phase Measure

Sur les mesures du contrat, **5 seuils sont atteints à v0** (DIT, complexité cyclomatique, ratio de dette,
inscription comptable, jetons JWT) et **la plupart ne le sont pas**. Les écarts se regroupent autour de quelques causes, qui seront classées par Pareto
en phase Analyze :

- **Une classe trop grosse**, `DomiAffaireServiceImpl` : en tête pour M1 (couplage, taille) et pour toutes les
  métriques CK.
- **Du code copié** dans les contrôleurs (M2 : même `try/catch` répété).
- **Aucun test** (M5 : 0 test, 0 % de couverture), donc aucune protection contre les régressions.
- **Des contrôles d'accès limités au rôle** (S1 0 / 4, S2 0 / 13) : l'application ne vérifie pas à qui appartient la
  ressource.
- **Des dépendances anciennes** (S4 : Spring Boot 3.1.10, Tomcat 10.1.19) et **un secret écrit en dur** (S3).
- **Des règles de saisie différentes entre client et API** (mot de passe, CIN), à l'origine d'un défaut confirmé.
- **Des erreurs ni journalisées ni montrées à l'utilisateur** (M3 : `System.out`, `printStackTrace`, 152 appels
  `console.*`) : la page blanche du blog vient d'une erreur écrite seulement dans la console.
- **Un client difficile à livrer et à faire évoluer** : build de production en échec, 405 `any`, une violation
  d'accessibilité critique sur chaque page mesurée.
- **Un processus de livraison manuel et rare** (DORA).

Les hypothèses notées par l'équipe avant la mesure sont confrontées à ces valeurs en phase Analyze, où les diagrammes
d'Ishikawa portent sur les 2 ou 3 défauts dominants.
