# Reconstruire les environnements de DomiAffaire (`infra/`)

Cette page suffit pour reconstruire, sur un poste neuf, l'environnement d'exécution et l'environnement de mesure, sans
rien demander à l'équipe. Une seule commande par environnement : `bash infra/provisionner.sh <environnement>`.
Si une étape ne donne pas le résultat écrit ici, voir « Pannes fréquentes » en bas de page.

## Les environnements

| Environnement | Ce qui est lancé | Projet compose | Ports | Données (volume) | Premier lancement |
|---|---|---|---|---|---|
| `actuelle` | la version actuelle, construite depuis le code de ce dossier (`compose.yaml`) | `domiaffaire-app` | 8080, 4200 | `domiaffaire-app_mongo-data` | ≈ 5 min |
| `v0` | la version de départ, construite depuis le tag `v0-baseline` (`compose.yaml` + `infra/env/v0.env`) | `domiaffaire` | 8080, 4200 | `domiaffaire_mongo-data` | ≈ 20 min |
| `staging` | la version publiée (`compose.staging.yaml`, `scripts/deploy.sh`) | `domiaffaire-staging` | 8080, 4200 | `domiaffaire-staging_mongo-staging` | non mesuré (téléchargement des images, ou construction locale ≈ 5 min) |
| `mesure` | v0 + SonarQube de mesure + toutes les mesures v0 (service `analyse`) | `domiaffaire` | 8080, 4200, 9000 | celui de v0 + volumes `domiaffaire_sonar*` | ≈ 20 min pour v0 + démarrage de SonarQube + analyses (durée totale non mesurée) |

Les durées viennent des essais de l'action 15 sur un poste de l'équipe (premier build sans cache). Les quatre
environnements utilisent les ports 8080 et 4200 : **un seul à la fois**. Le script vérifie les ports et n'arrête
jamais un autre environnement lui-même : il donne la commande à lancer.

Paramètres : la version actuelle prend les valeurs par défaut de `compose.yaml` ; v0 et la mesure prennent
`infra/env/v0.env` (sans secret). Il n'y a pas d'autre fichier dans `infra/env/` : un fichier pour la version actuelle
répéterait les valeurs par défaut, et le staging ne prend qu'un numéro de version (argument de la commande).

## Prérequis

| Outil | Version | Vérifier |
|---|---|---|
| Docker Desktop (Windows) ou Docker Engine (Linux), **lancé** | Docker Compose 2.17 ou plus | `docker compose version` |
| Git | toute version récente | `git --version` |
| Git Bash (Windows seulement : lancer toutes les commandes de cette page dans Git Bash) | fourni avec Git for Windows | `bash --version` (4 ou plus) |
| curl | fourni avec Git Bash et la plupart des Linux | `curl --version` |

Pour `mesure` : prévoir de la mémoire libre pour SonarQube (quantité minimale non mesurée).

## Pas à pas

### 1. Cloner le dépôt

```bash
git clone https://github.com/wassimouertani/domiaffaire-devops.git
cd domiaffaire-devops
```

Résultat attendu : un dossier `domiaffaire-devops` qui contient `compose.yaml` et `infra/provisionner.sh`.
Pour `mesure`, ce doit être un **clone normal** (cette commande), pas un `git worktree` (voir « Mesure »).

### 2. Lancer la version actuelle

```bash
bash infra/provisionner.sh actuelle
```

Résultat attendu, dans l'ordre :
- `ok     : bash …, Docker qui répond, Docker Compose …, git, curl`
- `ok     : port 8080 libre` et `ok     : port 4200 libre`
- `ok     : .env créé depuis .env.example : JWT_SECRET (48 octets) et ACCOUNTANT_SIGNUP_CODE tirés au hasard, non affichés`
  (au premier lancement ; ensuite : `.env présent, non modifié`)
- la construction des images, puis `Smoke test réussi : 4 contrôles sur 4.`
- `Environnement « actuelle » prêt : client http://localhost:4200 , API http://localhost:8080`

Le fichier `.env` reste sur le poste ; il n'est jamais commité (`.gitignore`) et le script ne le réécrit jamais.

### 3. Vérifier dans le navigateur

Ouvrir <http://localhost:4200>, créer un compte client (« S'inscrire »), puis se connecter. Résultat attendu :
l'espace client s'ouvre et le profil affiche le nom et le prénom saisis.

### 4. Arrêter

```bash
bash infra/provisionner.sh actuelle --arret
```

Résultat attendu : `ok     : arrêté ; relancer : bash infra/provisionner.sh actuelle`. Rien n'est supprimé : en
relançant l'étape 2, le compte créé à l'étape 3 est toujours là.

### 5. Lancer v0 (version de départ, pour les mesures)

```bash
bash infra/provisionner.sh v0
```

Résultat attendu : `ok     : route publique /api/visitors/packs (HTTP 200)`, `ok     : page du client servie (<app-root>)`,
puis `Environnement « v0 » prêt`. Le premier lancement est long (≈ 20 min) : le code est pris sur GitHub au tag
`v0-baseline`. v0 n'a pas d'actuator : le contrôle porte sur une route publique et sur la page du client.

Arrêt : `bash infra/provisionner.sh v0 --arret`.

### 6. Mesure : SonarQube et toutes les mesures v0

```bash
read -rsp "Mot de passe admin SonarQube : " SONAR_ADMIN_PASSWORD; echo
export SONAR_ADMIN_PASSWORD
bash infra/provisionner.sh mesure
```

- **Mot de passe** : au moins 12 caractères, dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial (règles
  des comptes locaux SonarQube). Sur un serveur neuf, il remplace `admin/admin` ; ensuite, redonner le même. Le noter
  dans votre gestionnaire de mots de passe : sans lui, le serveur ne peut plus être préparé (voir pannes).
- **Clone normal obligatoire** : dans un `git worktree`, le fichier `.git` pointe vers un chemin du poste qui n'existe
  pas dans le conteneur `analyse`. Échec réel (essai 7 de l'action 15) :
  `fatal: not a git repository: /repo/C:/…/.git/worktrees/action15`, puis `tar: This does not look like a tar archive`.
  Le script refuse donc `mesure` si `.git` n'est pas un dossier.

Résultat attendu :
- v0 lancée (ou `ok     : v0 déjà lancée`), puis `ok     : SonarQube prêt sur http://localhost:9000` (plusieurs minutes
  au premier démarrage) ;
- la sortie de chaque `scripts/analyse-*.sh`, avec « identique » ou « DIFFÉRENT » pour chaque chiffre de
  `docs/mesures/v0/` ;
- `ok     : docs/mesures inchangé` ;
- le bilan. Chaque script de mesure sort en erreur dès qu'une ligne est « DIFFÉRENT » ; le script d'approvisionnement
  lit donc toute la sortie :
  - **réussite** si tout est « identique », ou si les seules différences sont `S4 npm audit` et `S4 Trivy` : ces deux
    lignes dépendent de la base de vulnérabilités du jour (le script de mesure le dit), pas du code de v0. Elles sont
    affichées sous `Écarts permis (base de vulnérabilités du jour, pas un changement du code de v0) :`, puis
    `ok     : mesures terminées : toutes les autres comparaisons sont « identique »` ;
  - **échec** si une autre ligne est « DIFFÉRENT » (`Différences hors npm audit et Trivy :` puis la liste), si un
    script s'est arrêté avant sa ligne `== Terminé` (plantage), ou si les mesures n'ont pas atteint leur résumé
    (préparation de SonarQube en échec). Dans ce cas, ne rien changer dans `docs/mesures/` et le signaler à l'équipe.
  La sortie complète est gardée dans `analyse-sortie/provisionner/` (non commité).

Arrêt (v0 et SonarQube) : `bash infra/provisionner.sh mesure --arret`.

### 7. Staging (version publiée)

```bash
bash infra/provisionner.sh staging 1.0.120     # images publiées sur GHCR (versions : page « Packages » du dépôt)
bash infra/provisionner.sh staging             # sans version : images CONSTRUITES ICI depuis le code de ce dossier
```

Résultat attendu : `Smoke test réussi : 4 contrôles sur 4.` puis `Version … déployée sur le staging`. Sans version, le
script l'écrit en clair (`CONSTRUCTION LOCALE`) et donne aux images la version `local-<commit>`.
Arrêt : `bash infra/provisionner.sh staging --arret`.

## Ce que garantit le script

- Il vérifie les outils, puis les ports, **avant** de lancer quoi que ce soit.
- Il crée `.env` s'il manque, et ne modifie jamais un `.env` existant.
- Il n'affiche aucun secret (clé JWT, code comptable, mot de passe SonarQube).
- Il ne supprime jamais de volume ni de conteneur (`--arret` = `docker stop`), et n'arrête jamais un autre
  environnement.
- On peut relancer la même commande sans risque : au second passage, les conteneurs `api` et `web` peuvent être
  recréés (l'attestation de provenance ajoutée par BuildKit change à chaque build, même si l'image est la même) ;
  MongoDB et les données sont gardés.
- Le pipeline le vérifie sur un runner vierge (workflow `infra`, à chaque PR qui touche l'environnement).

## Pannes fréquentes

| Message | Cause | Solution |
|---|---|---|
| `Docker ne répond pas` | Docker Desktop arrêté | lancer Docker Desktop, attendre « Engine running », relancer |
| `Docker Compose … trop ancien` | Docker Desktop ancien | mettre Docker Desktop à jour (Compose 2.17 ou plus) |
| `port 8080 occupé ; pour l'arrêter : …` | un autre environnement (ou un autre programme) tient le port | lancer la commande affichée, puis relancer |
| `Le fichier .env existe mais JWT_SECRET y est vide` | `.env` copié à la main sans clé | lancer la commande `sed …` affichée (clé aléatoire, non affichée), puis relancer |
| `« mesure » demande un clone normal` | dossier créé par `git worktree` | faire un `git clone` (étape 1) et y lancer la commande |
| `SONAR_ADMIN_PASSWORD est exigé` ou `ne suit pas les règles` | mot de passe absent ou trop simple | voir étape 6 |
| `Serveur déjà configuré : donner SONAR_TOKEN (ou SONAR_ADMIN_PASSWORD)` | SonarQube déjà préparé avec un autre mot de passe | redonner le mot de passe choisi la première fois ; s'il est perdu, voir avec l'équipe avant de supprimer les volumes `domiaffaire_sonar*` |
| `Différences hors npm audit et Trivy` | une mesure v0 n'est plus identique | ne rien modifier dans `docs/mesures/` ; envoyer le journal (`analyse-sortie/provisionner/`) à l'équipe |
| `script arrêté avant sa ligne « == Terminé » (plantage)` ou `arrêtées avant leur résumé` | un outil manque, ou SonarQube n'a pas pu être préparé | lire la fin du journal indiqué : le message du script dit ce qui manque |
| `ERESOLVE` pendant la construction du client | conflit de versions npm | déjà géré dans l'image (`--legacy-peer-deps`) ; signaler si cela apparaît |
| `$'\r': command not found` | script récupéré avec des fins de ligne Windows | `git config core.autocrlf` : refaire le clone ; `.gitattributes` impose LF pour les `.sh` |
| premier lancement très long | aucune image en cache | normal (≈ 5 min version actuelle, ≈ 20 min v0) |
