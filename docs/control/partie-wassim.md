# Phase Control : partie de Wassim Ouertani (actions 3, 9, 10, 16, 17, 25, 28, 29, 30)

La phase Control vérifie que l'amélioration tient : des verrous empêchent le retour en arrière, puis les mesures v0 sont
refaites avec les mêmes outils. Cette partie couvre S3 (Authenticité), S4 (Résistance) et les 4 indicateurs DORA.

**Commit mesuré : le tag `v1-final` (`a9c3044`), le 26/12/2026.** La mesure a été lancée par le push du tag : workflow
`mesure-v1`, run [52025224059](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52025224059). Une première mesure avait été faite sur `799eaec`, avant le tag : les
valeurs de S3 et S4 sont les mêmes. Seules les valeurs DORA ont changé, car il y a eu 2 livraisons de plus.

## 1. Ce qui empêche le retour en arrière

| Verrou | Où | Ce qu'il bloque | Mesure protégée |
|---|---|---|---|
| Job « Secrets (Gitleaks) » | `.github/workflows/securite.yml` (action 17) | un secret dans les fichiers ou dans un commit depuis `v0-baseline` | S3 |
| Tests `S3AuthenticiteIT` (12 cas) | `api/src/test/.../mesures/` (action 28) | une inscription comptable sans code valide, un jeton JWT invalide accepté | S3 |
| Job « Dépendances », seuil S4 | `securite.yml`, `scripts/s4_cvss9.py --bloquant` (actions 3, 17) | une vulnérabilité CVSS ≥ 9 dont le correctif existe depuis plus d'un mois | S4 |
| Job « Dépendances », délais écrits | `scripts/s4_registre.py --bloquant`, `qualite/delais-correction.json` (actions 3, 17) | une vulnérabilité sans délai de correction, ou avec un délai dépassé | S4 |
| Même contrôle chaque lundi sur `develop` | `securite.yml` (`schedule`) | une CVE publiée sans aucun nouveau commit | S4 |
| Smoke test après chaque déploiement | `scripts/smoke-test.sh`, `scripts/deploy.sh` (actions 16, 29) | une version livrée qui ne répond pas ; le retour arrière est affiché | DORA |
| 10 contrôles obligatoires sur `develop` et `main` | règles de branche GitHub | la fusion d'une PR dont un job est rouge | toutes |

**Le contrôle a déjà servi.** Le 23/12/2026, le job « Dépendances » est passé au rouge sur les PR (pipeline `ci` n° 99) :
`CVE-2026-118028`, `tomcat-embed-core`, CVSS 9,1, corrigée dans Tomcat 11.0.29. Cette CVE n'était pas dans la mesure du
15/12, qui donnait 0. La correction (PR #67, Firas) est arrivée sur `develop` le 25/12. Sans ce contrôle, S4 serait repassé
de 0 à 1 sans que personne ne le voie : c'est la différence entre une mesure faite une fois et une mesure surveillée.

## 2. Re-mesure de S3 et S4

**Mêmes outils et mêmes règles que v0** : Gitleaks 8.30.1 avec `.gitleaks.toml`, Trivy 0.77.0, npm 10.8.2, SonarQube
26.10.0.133078, et le même calcul (`scripts/s4_cvss9.py`). Les scripts s'arrêtent si une de ces versions est
différente. Les différences voulues sont écrites en tête de `scripts/mesure-v1-wassim.sh`.

**Comment la rejouer.** `DATE_MESURE=2026-12-26 bash scripts/mesure-v1-wassim.sh`, ou le workflow `mesure-v1`.
Les bases de vulnérabilités changent chaque jour : un rejeu plus tard peut trouver de nouvelles alertes sur le même code.
Le tableau est écrit par `scripts/mesure_v1_resume_wassim.py`, qui relit les valeurs v0 dans `docs/mesures/v0`.
Fichiers bruts : `docs/mesures/v1/` (tableau : `resume-wassim-v1.md`).

| Mesure | v0 | v1 | Seuil du contrat | Atteint ? |
|---|---|---|---|---|
| S3 secrets en dur : fichiers et commits depuis `v0-baseline` (Gitleaks) | 1 | 0 ; 0 | 0 | oui |
| S3 secrets en dur : historique complet, code de v0 compris (information) | 1 | 1 | - | - |
| S3 CWE-798 dans SonarQube (API ; client) | 0 ; 0 | 0 ; 0 | 0 | oui |
| S3 inscriptions comptables sans code valide refusées | 2 / 2 | 2 / 2 | 100 % | oui |
| S3 jetons JWT mal signés ou expirés refusés | 3 / 3 | 3 / 3 | 100 % | oui |
| S4 CVSS ≥ 9 avec correctif depuis plus d'un mois (API ; client) | 18 ; 4 | 0 ; 0 | 0 | oui |
| S4 alertes du client critiques en CVSS v4, score v3 absent ou < 9 (information, hors règle) | 9 | 8 | - | - |
| S4 vulnérabilités sans délai de correction écrit | 360 | 0 | 0 | oui |
| S4 vulnérabilités restantes (API ; client), information | 99 ; 261 | 1 ; 257 | - | 0 échéance dépassée |
| S4 appels actifs à `bypassSecurityTrustHtml` (en commentaire) | 2 (6) | 0 (0) | 0 | oui |

### 2.1 Le secret de v0 reste dans l'historique

Le code comptable écrit en dur est toujours visible dans `v0-baseline`, la version de référence, que nous ne modifions
jamais. Le contrat demande 0 « dans le code et dans l'historique » : c'est atteint pour tout ce qui a été écrit depuis v0,
pas pour le commit de v0 lui-même. Le risque est traité autrement : ce code est **révoqué**. L'API lit le code dans une
variable d'environnement et refuse l'ancien (cas « ancien code écrit en dur à v0 » de `S3AuthenticiteIT` : 400).

### 2.2 Ce que la règle S4 ne voit pas

Le contrat définit « critique » par le score **CVSS v3.1**, et la mesure lit ce score depuis v0. Or des alertes récentes de
GitHub n'ont qu'un score **CVSS v4**. Dans le client, 8 alertes sont critiques en v4 mais ne sont pas comptées : 6 n'ont
pas de score v3 (`cross-spawn`, `elliptic`, `form-data`, `piscina`, `pbkdf2` × 2) et 2 ont un score v3 plus bas
(`shell-quote` 8,1 ; `tar` 7,5). Il y en avait 9 à v0.

- **La règle n'est pas changée ici**, pour que v0 et v1 restent comparables. Le « 0 » du tableau veut dire : 0 au sens du
  contrat, pas « aucune alerte critique ».
- **Conséquence dans le registre :** les 6 alertes sans score v3 ont reçu le délai le plus long (12 mois), prévu pour les
  vulnérabilités basses. Ce délai est trop long pour elles.
- **Exposition :** 7 des 8 alertes concernent des outils de développement, non livrés dans l'application. `cross-spawn`
  n'est pas marqué comme tel dans `package-lock.json`.
- **Décision proposée :** mettre à jour les paquets concernés (6 alertes sur 8 ont un correctif compatible ; `tar` et
  `piscina` demandent une version majeure des outils Angular), puis lire aussi le score v4 dans les 2 scripts, avec v0
  recalculé de la même façon.

### 2.3 Vulnérabilités restantes

258 vulnérabilités restent (API 1, client 257), contre 360 à v0. Le client en a donc presque autant qu'à v0 (261) : elles
viennent surtout d'Angular 15 et de ses outils, dont la mise à jour majeure est hors du périmètre de l'action 3. Chacune a
un délai écrit dans `docs/mesures/v1/securite/registre-vulnerabilites.csv`. Première échéance : 15/03/2027. À cette
date, le pipeline deviendra rouge si rien n'est fait : la migration d'Angular doit être planifiée avant.

## 3. DORA v1

**Méthode.** Définitions de `docs/mesures/v0/dora.md` (section 5), calculées par `scripts/dora.py` à partir de traces :
déploiements de l'environnement GitHub `staging`, PR et pipelines de `develop`. v0 est une estimation tirée d'un
témoignage : la comparaison donne un ordre de grandeur, pas un écart précis. Fichiers : `docs/mesures/v1/dora/`.

| Indicateur | v0 (estimé) | v1 (mesuré au tag) | Amélioré ? |
|---|---|---|---|
| Fréquence de déploiement | ≈ 1 par mois | 3 déploiements en 25,2 jours, soit 3,6 par mois | oui, mais les 3 ont eu lieu le même jour (26/12) |
| Délai de mise en production, médiane | ≈ 2 semaines | 11,9 jours (78 PR) ; 11,1 jours pour les 25 PR qui changent l'application | un peu plus court ; v0 est une estimation |
| Taux d'échec des changements | 25 % (1 / 4) | 0 % (0 / 3) | pas de conclusion avec 3 déploiements |
| Temps de rétablissement | < 1 heure (1 incident) | 24 min, médiane de 2 pipelines rouges sur `develop` (35 et 14 min) | même niveau ; aucun déploiement en échec |

**Interprétation.**
- **La cible de l'action 16 est atteinte** (« déploiement à chaque fusion sur `main` ») : les 3 fusions sur `main` ont été
  déployées sans étape manuelle. La dernière est la version `1.0.179`, le code du tag `v1-final`.
- **Livrer plus souvent a réduit l'attente.** Après la première livraison, 10 PR étaient fusionnées et pas encore
  déployées. Nous avons donc décidé de livrer après chaque lot. Au tag, il n'en reste aucune.
- **Le délai reste long** : des PR prêtes au début de décembre ont attendu la première livraison du 26/12. Cette attente
  explique les 11,9 jours, pas la durée du pipeline (environ 12 minutes jusqu'au staging).
- **Temps de rétablissement :** à v0 il s'agit d'une démonstration réparée à la main ; à v1, d'un pipeline rouge sur
  `develop` corrigé avant toute livraison. Le chiffre est proche, mais l'erreur est vue plus tôt.

**Limites.** 3 déploiements le même jour et 2 incidents, c'est trop peu pour parler de tendance. Le staging du pipeline vit
le temps du job. Pour confirmer ces valeurs, il faudrait garder un rythme de livraison régulier pendant plusieurs semaines.

## 4. Qualité en usage (action 25)

À v1 : U1 = 93,3 % (cible atteinte), U2 sans hausse significative (p = 0,40) et SUS = 64,0 (cible de 68 **non atteinte**).
Ces résultats sont fragiles : 5 réponses à v1, 3 temps utilisables et des anomalies décrites dans
`docs/improve/partie-wassim.md`, action 25.

## 5. Lignes pour `docs/tableau-de-bord.md`

| Caractéristique | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Sécurité (Authenticité) | S3 secrets écrits en dur (Gitleaks) | 1 | 0 depuis v0 | 0 | Oui : code lu depuis l'environnement (action 9), contrôle bloquant (action 17). L'ancien code reste dans l'historique de v0, révoqué (2.1) |
| Sécurité (Authenticité) | S3 inscriptions comptables sans code valide refusées | 2 / 2 | 2 / 2 | 100 % | Oui : maintenu, rejoué à chaque PR (action 28) |
| Sécurité (Authenticité) | S3 jetons JWT mal signés ou expirés refusés | 3 / 3 | 3 / 3 | 100 % | Oui : maintenu, rejoué à chaque PR (action 28) |
| Sécurité (Résistance) | S4 CVSS ≥ 9 avec correctif depuis plus d'un mois (API ; client) | 18 ; 4 | 0 ; 0 | 0 | Oui, en CVSS v3.1 comme le demande le contrat (actions 3, 17) ; 8 alertes critiques en v4 seulement restent dans le client (2.2) |
| Sécurité (Résistance) | S4 vulnérabilités sans délai de correction écrit | 360 | 0 | 0 | Oui : 258 restantes, chacune avec son échéance (action 3) |
| Sécurité (Résistance) | S4 appels actifs à `bypassSecurityTrustHtml` | 2 | 0 | 0 | Oui (action 10) |
| Processus (DORA) | Fréquence de déploiement | ≈ 1 / mois (estimé) | 3,6 / mois | à chaque fusion sur `main` | Oui : 3 fusions, 3 déploiements automatiques (action 16), mais tous le même jour (3) |
| Processus (DORA) | Délai de mise en production, médiane | ≈ 2 semaines (estimé) | 11,9 jours | relevé dans les traces | Oui, relevé ; encore long, car les PR ont attendu la première livraison (3) |
| Processus (DORA) | Taux d'échec des changements | 25 % (1 / 4) | 0 % (0 / 3) | - | Pas de seuil ; pas de conclusion avec 3 déploiements |
| Processus (DORA) | Temps de rétablissement | < 1 h | 24 min (pipelines de `develop`) | - | Pas de seuil ; même niveau |
| Qualité en usage | U1 tâches réussies sans aide | 94,4 % (sessions) ; 91 % (questionnaire) | 93,3 % | ≥ 78 % | Oui (4) |
| Qualité en usage | U2 temps de C2, moyenne géométrique | 138 s | 163 s | pas de hausse significative | Oui (p = 0,40), à confirmer : 7 temps seulement (4) |
| Qualité en usage | U3 score SUS moyen | 53,3 | 64,0 | ≥ 68 | Non : formulaire de domiciliation à simplifier (4) |
