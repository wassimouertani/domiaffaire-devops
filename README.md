# DomiAffaire : DevOps × Qualité

[![ci](https://github.com/wassimouertani/domiaffaire-devops/actions/workflows/ci.yml/badge.svg?branch=develop)](https://github.com/wassimouertani/domiaffaire-devops/actions/workflows/ci.yml)

DomiAffaire est une plateforme web de domiciliation d'entreprises : demandes de domiciliation, consultations avec un
comptable, packs, échéances, documents, blog et FAQ, pour 4 rôles (visiteur, client, comptable, administrateur).

**But de ce dépôt** : améliorer une application existante avec la démarche DMAIC, sans nouvelle fonctionnalité. Chaque
action DevOps part d'un défaut mesuré, et chaque mesure est refaite après l'action. Projet de fin de module ISAMM
3INLOG 2026-2027 (DevOps & IaC, Qualité du Logiciel).

| Je veux… | Section |
|---|---|
| lancer l'application | [Démarrage rapide](#démarrage-rapide) |
| modifier le code | [Développement local](#développement-local) et [Contribuer](#contribuer) |
| lancer les tests | [Tests](#tests) |
| comprendre pourquoi une PR est refusée | [Pipeline](#pipeline) et [Quality Gate](#quality-gate) |
| livrer ou revenir en arrière | [Déploiement et retour arrière](#déploiement-et-retour-arrière) |

## Technologies

| Partie | Technologies |
|---|---|
| API (`api/`) | Java 17, Spring Boot 4.1, Spring Security (JWT), Maven |
| Client web (`web-client-07-06-2024/`) | Angular 15.2, TypeScript, Tailwind CSS |
| Base de données | MongoDB 6.0 |
| Tests | JUnit, MockMvc, Testcontainers, JaCoCo |
| Qualité et sécurité | SonarQube 26.10, ESLint, Gitleaks 8.30.1, Trivy 0.77.0, `npm audit` |
| Livraison | Docker, Docker Compose, GitHub Actions, GitHub Container Registry (GHCR) |

## Prérequis

- **Pour lancer l'application** : Git, Docker Desktop lancé, ports 8080 et 4200 libres.
- **Pour modifier le code** : en plus, un JDK 17 ou plus récent et Node.js 20 (npm 10). Maven n'est pas à installer
  (`mvnw`).
- **Sous Windows** : lancer les commandes de cette page dans **Git Bash**.

## Démarrage rapide

Une commande par environnement (version actuelle, v0, mesure, staging), avec les pannes fréquentes :
[infra/README.md](infra/README.md).

```bash
git clone https://github.com/wassimouertani/domiaffaire-devops.git
cd domiaffaire-devops

# 1. Configuration : .env n'est jamais commité. La clé JWT est tirée au hasard sur votre poste.
cp .env.example .env
sed -i "s|^JWT_SECRET=.*|JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')|" .env

# 2. Lancer une version publiée (images téléchargées depuis GHCR, puis smoke test)
bash scripts/deploy.sh 1.0.120
#    ou construire la version actuelle depuis le code du dépôt : docker compose up --build -d

# 3. Données de départ : 1 administrateur, 3 packs, 4 questions fréquentes
read -rsp "Mot de passe administrateur (8 caractères ou plus, minuscule, majuscule, chiffre) : " ADMIN_PASSWORD
export ADMIN_PASSWORD
bash scripts/donnees-demo.sh staging
```

Client : <http://localhost:4200>. API : <http://localhost:8080>. Santé : <http://localhost:8080/actuator/health>.

`1.0.120` est la première version publiée. Les suivantes sont dans les
[paquets du dépôt](https://github.com/wassimouertani?tab=packages&repo_name=domiaffaire-devops).

Arrêter, en gardant les données : `docker compose -p domiaffaire-staging stop`.

### Quel fichier Compose lance quoi ?

| Commande | Ce qui est lancé |
|---|---|
| `bash scripts/deploy.sh <version>` (`compose.staging.yaml`) | **la version actuelle**, à partir des images publiées |
| `docker compose up --build -d` (`compose.yaml`) | **la version actuelle**, construite depuis le code du dépôt (projet `domiaffaire-app`) |
| `docker compose --env-file .env --env-file infra/env/v0.env up --build -d` | **la version de départ (v0)**, construite depuis le tag `v0-baseline` : elle sert aux mesures (projet `domiaffaire`) |
| `docker compose --env-file .env --env-file infra/env/v0.env --profile sonarqube up -d sonarqube` | SonarQube de mesure sur <http://localhost:9000> (avec sa base ; sans le nom du service, la commande lance aussi l'application v0) |
| `docker compose --env-file .env --env-file infra/env/v0.env run --rm analyse` | toutes les mesures v0 ([protocole](docs/mesures/v0/README.md)) |

Les trois premières utilisent les mêmes ports (8080 et 4200) : une seule à la fois. Avec `--env-file`, Compose ne lit
plus `.env` de lui-même : d'où `--env-file .env` en premier. Sans fichier `.env`, si `JWT_SECRET` est défini sur le
poste : `docker compose --env-file infra/env/v0.env …`. Sans `infra/env/v0.env`, le service `analyse` saute les tests
HTTP au lieu de mesurer la version actuelle.

### Variables

Toutes sont décrites dans [`.env.example`](.env.example). Une variable déjà définie sur le poste passe avant `.env`.

| Variable | Rôle |
|---|---|
| `JWT_SECRET` | **obligatoire** : clé de signature des jetons (Base64, au moins 256 bits) |
| `ACCOUNTANT_SIGNUP_CODE` | code demandé à l'inscription d'un comptable ; vide : inscription refusée |
| `CORS_ORIGIN` | adresse du client autorisée par l'API (défaut `http://localhost:4200`) |
| `ADMIN_PASSWORD` | lue par `scripts/donnees-demo.sh` seulement, à ne pas écrire dans un fichier |

## Développement local

Arrêter d'abord le staging, la version actuelle et v0 s'ils tournent (mêmes ports, voir « En cas de problème »).
Trois terminaux :

```bash
# 1. Base de données
docker run --rm --name domiaffaire-dev-mongo -p 27017:27017 mongo:6.0
```

```bash
# 2. API : http://localhost:8080
cd api
export JWT_SECRET="$(openssl rand -base64 48 | tr -d '\n')"
./mvnw spring-boot:run
```

```bash
# 3. Client : http://localhost:4200, rechargé à chaque modification
cd web-client-07-06-2024
npm ci --legacy-peer-deps
npm start
```

`--legacy-peer-deps` est nécessaire : l'éditeur TinyMCE déclare une version d'Angular plus récente que celle du projet.

## Tests

Dans `api/`, avec `JWT_SECRET` défini :

| Commande | Ce qu'elle lance |
|---|---|
| `./mvnw test` | tests unitaires |
| `./mvnw verify` | tests unitaires et d'intégration (`*IT`) ; Docker doit être lancé (MongoDB en conteneur) |
| `./mvnw verify -Dit.test=SanteIT -DskipUTs=true` | une seule classe d'intégration |

Application lancée : `bash scripts/smoke-test.sh` fait 4 contrôles (santé, route publique, route protégée, client).

## Pipeline

Workflow [`ci.yml`](.github/workflows/ci.yml), à chaque pull request et à chaque push sur `develop` et `main` :

```mermaid
flowchart LR
  A[Build API] --> B[Tests unitaires] --> C[Tests d'intégration] --> D[Couverture] --> E[Analyse API]
  F[Build client] --> G[Analyse client]
  S[Sécurité]
  E --> P[Artefact]
  G --> P
  S --> P
  P -->|main seulement| I[Images GHCR] --> K[Déploiement et smoke test]
```

Un job rouge bloque la fusion. Les contrôles de sécurité tournent aussi chaque lundi, car une nouvelle vulnérabilité
peut être publiée sans aucun commit.

## Quality Gate

Seuils bloquants, versionnés dans [`qualite/quality-gate.json`](qualite/quality-gate.json) et justifiés dans le
[contrat qualité](docs/contrat-qualite.md) :

| Contrôle | Seuil | Portée |
|---|---|---|
| Couverture des lignes | ≥ 80 % | nouveau code de l'API |
| Lignes dupliquées | ≤ 3 % | nouveau code |
| Note de sécurité | A | nouveau code |
| Note de dette technique | A (ratio < 5 %) | tout le code |
| Classes couplées à plus de 20 classes | 0 | API |
| Fichiers de plus de 750 lignes (Java) ou 1000 lignes (TypeScript) | 0 | tout le code |
| Complexité cognitive > 15, complexité cyclomatique > 20 | 0 méthode | tout le code |
| `System.out`, `System.err`, `printStackTrace` | 0 | API |
| Plus de 7 niveaux d'héritage | 0 classe | API |
| ISO 5055 | 0 nouvelle occurrence | tout le code |
| `console` (ESLint, `no-console`) | 0 | tout le client |
| `any` (ESLint, `no-explicit-any`) | 0 | lignes ajoutées ou modifiées du client |

## Sécurité

| Contrôle bloquant ([`securite.yml`](.github/workflows/securite.yml)) | Seuil |
|---|---|
| Secrets dans les fichiers et les commits depuis `v0-baseline` (Gitleaks) | 0 |
| Dépendances CVSS ≥ 9 dont le correctif existe depuis plus d'un mois (Trivy, `npm audit`) | 0 |
| Vulnérabilités sans délai de correction écrit, ou au délai dépassé | 0 |

Délais de correction : [`qualite/delais-correction.json`](qualite/delais-correction.json).

**Aucun secret dans le dépôt** : ils passent par l'environnement ou par `.env`.

## Déploiement et retour arrière

1. Ouvrir une PR `develop` → `main`, la faire relire, la fusionner.
2. Le pipeline publie les images `1.0.<numéro d'exécution>` sur GHCR, les déploie dans l'environnement GitHub
   `staging` et lance le smoke test. Ce staging ne dure que le temps du job.
3. Sur un poste, la même commande installe la même version :

```bash
bash scripts/deploy.sh 1.0.<numéro>
```

**Retour arrière** : la même commande avec la version précédente, affichée à chaque déploiement. Les données restent.
Si le smoke test échoue, le script affiche les journaux et sort en code 1.

## Contribuer

1. Partir de `develop` : `git checkout develop`, `git pull`, puis `git checkout -b feature/<n° d'action>-<nom>`.
2. Faire de petits commits préfixés : `feat`, `fix`, `refactor`, `test`, `ci`, `docs`, `chore`.
3. Une modification de l'API arrive avec ses tests, dans la même PR.
4. Ouvrir une PR vers `develop`. Il faut le pipeline vert, et l'approbation et un commentaire d'un autre membre.

`main` et `develop` sont protégées : aucun push direct. Un seuil du contrat ne change que par un commit justifié.
Règles complètes : [convention de travail](docs/convention-de-travail.md).

## Contenu du dépôt

| Dossier | Contenu |
|---|---|
| `api/`, `web-client-07-06-2024/` | code de l'application |
| `docker/`, `scripts/`, `.github/workflows/` | images, scripts de mesure et de déploiement, pipelines |
| `qualite/`, `outils/` | seuils du Quality Gate, délais de correction, outils de mesure |
| [`docs/define/`](docs/define), [`docs/mesures/`](docs/mesures), [`docs/analyze/`](docs/analyze), [`docs/improve/`](docs/improve), [`docs/control/`](docs/control) | une étape DMAIC par dossier |
| [`docs/contrat-qualite.md`](docs/contrat-qualite.md) | mesures, seuils et sources |

## Équipe

Wassim Ouertani (chef de projet), Ines Cherif, Firas Chabouh, Rihab Gharbi.

## En cas de problème

| Message | Solution |
|---|---|
| `JWT_SECRET manquant` | refaire l'étape 1 du démarrage rapide |
| `le port 8080 est déjà utilisé` | arrêter l'autre environnement : `docker compose stop` (version actuelle), `docker compose -p domiaffaire stop` (v0) ou `docker compose -p domiaffaire-staging stop` (staging) |
| Port 27017 déjà utilisé (MongoDB installée sur le poste) | l'utiliser directement, sans lancer le conteneur du terminal 1 |
| Aucun pack dans le formulaire de domiciliation | lancer `scripts/donnees-demo.sh` (étape 3) |
| `Could not find a valid Docker environment` pendant `./mvnw verify` | lancer Docker Desktop |
| `ERESOLVE` pendant `npm ci` | ajouter `--legacy-peer-deps` |
