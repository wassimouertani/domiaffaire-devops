# S4 Résistance — mesures v0

Responsable : Wassim Ouertani. Version mesurée : tag `v0-baseline` (commit `84216f3`), sans aucune modification du code.

Rappel du contrat (`docs/contrat-qualite.md`, S4) :
- vulnérabilités critiques (CVSS ≥ 9) dont le correctif est sorti depuis plus d'un mois : seuil v1 = **0** ;
- vulnérabilités restantes sans délai de correction écrit : seuil v1 = **0** ;
- appels actifs à `bypassSecurityTrustHtml` : seuil v1 = **0**.

---

## 1. Outils et commandes

| Partie | Outil + version | Commande | Rapport |
|---|---|---|---|
| Client (Angular) | `npm audit` (npm **10.8.2**, Node 20.19.4), lit `package-lock.json` | `npm audit --json --package-lock-only > …\npm-audit-v0.json` (dans `v0\web-client-07-06-2024`) | `npm-audit-v0.json` |
| API (Maven) | **Trivy 0.77.0** (image `aquasec/trivy:0.77.0`), base de vulnérabilités `trivy-db:2` téléchargée le 07/12/2026 | voir ci-dessous | `trivy-api-v0.json` |
| `bypassSecurityTrustHtml` | `grep` | `grep -rn "bypassSecurityTrustHtml" web-client-07-06-2024/src` (dans le worktree v0) | — |

Commande Trivy (dans `domiaffaire-devops`) :
```cmd
docker run --rm -v trivy-cache:/root/.cache/trivy -v "%USERPROFILE%\.m2:/root/.m2:ro" ^
  -v "C:\...\projet-sana\v0\api:/src:ro" -v "%cd%\docs\mesures\v0\securite:/out" ^
  aquasec/trivy:0.77.0 fs --scanners vuln --offline-scan --format json --output /out/trivy-api-v0.json /src
```
`--offline-scan` + cache Maven local (`~/.m2`, rempli par `mvnw compile`) : Maven Central avait bloqué les requêtes
(HTTP 429) lors d'un premier essai. Le code v0 est monté en lecture seule.

Un seul outil est utilisé pour l'API (Trivy) ; il sera réutilisé en v1, avec la même version.

**Commande npm de référence :** `npm audit --json --package-lock-only` (elle lit seulement `package-lock.json`, sans
installer les paquets) ; c'est celle de `scripts/analyse-wassim.sh`, à réutiliser en v1. Le premier relevé avait été
fait avec `npm audit --json` après `npm ci --legacy-peer-deps` : le script a vérifié que les deux commandes donnent
exactement les mêmes nombres par niveau (« identique »).

**CVSS ≥ 9 et date du correctif :** calculés par `scripts/s4_cvss9.py` à partir des deux rapports ci-dessus
(résultat : `s4-cvss9-v0.csv`, une ligne par vulnérabilité). Même script en v1.

---

## 2. Résultats : nombre de vulnérabilités par niveau

| Niveau | Client (`npm audit`) | API (Trivy) |
|---|---|---|
| Critique | 11 paquets | 12 |
| Haute | 48 | 38 |
| Moyenne | 83 | 36 |
| Basse | 13 | 13 |
| **Total** | **155** (261 alertes uniques) | **99** |

Client : 1 455 dépendances (169 de production, 1 286 de développement, 42 optionnelles). Les 11 paquets critiques
sont tous des dépendances **indirectes**.

## 3. Vulnérabilités CVSS ≥ 9 (critère du contrat)

Le niveau « critique » des outils n'est pas le critère du contrat : on retient le **score CVSS v3 ≥ 9**.

### 3.1 API (Trivy) : 18 vulnérabilités CVSS ≥ 9, toutes avec une version corrigée

Date du correctif = date de sortie de la **première version corrigée publique**, toutes branches confondues
(versions données par Trivy dans `FixedVersion`, date de dépôt du `.pom` sur Maven Central).

| CVE | Composant (version v0) | CVSS | Première version corrigée publique | Sortie le | Plus d'un mois au 07/12/2026 ? |
|---|---|---|---|---|---|
| CVE-2025-24813 | tomcat-embed-core 10.1.19 | 10 | 10.1.35 | 2025-02-04 | oui |
| CVE-2026-41293 | tomcat-embed-core 10.1.19 | 9.8 | 11.0.22 | 2026-05-01 | oui |
| CVE-2026-43512 | tomcat-embed-core 10.1.19 | 9.8 | 11.0.22 | 2026-05-01 | oui |
| CVE-2026-65905 | tomcat-embed-core 10.1.19 | 9.8 | 11.0.25 | 2026-08-12 | oui |
| CVE-2024-50379 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.34 | 2024-12-05 | oui |
| CVE-2024-56337 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.34 | 2024-12-05 | oui |
| CVE-2025-31651 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.40 | 2025-04-01 | oui |
| CVE-2026-47892 | spring-webflux 6.0.18 | 9.8 | 7.0.9 | 2026-08-20 | oui |
| CVE-2026-47884 | spring-webmvc 6.0.18 | 9.8 | 7.0.9 | 2026-08-20 | oui |
| CVE-2022-1471 | snakeyaml 1.33 | 9.8 | 2.0 | 2023-02-26 | oui |
| CVE-2025-55754 | tomcat-embed-core 10.1.19 | 9.7 | 11.0.11 | 2025-09-01 | oui |
| CVE-2026-43515 | tomcat-embed-core 10.1.19 | 9.1 | 11.0.22 | 2026-05-01 | oui |
| CVE-2026-55276 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.56 | 2026-06-17 | oui |
| CVE-2026-65182 | tomcat-embed-core 10.1.19 | 9.1 | 11.0.25 | 2026-08-12 | oui |
| CVE-2026-68525 | tomcat-embed-core 10.1.19 | 9.1 | 11.0.25 | 2026-08-12 | oui |
| CVE-2025-66614 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.50 | 2025-12-02 | oui |
| CVE-2024-38821 | spring-security-web 6.1.8 | 9.1 | 5.7.13 | 2024-10-21 | oui |
| CVE-2026-22732 | spring-security-web 6.1.8 | 9.1 | 6.5.9 | 2026-03-16 | oui |

Remarques :
- Plusieurs correctifs sont sortis **avant** la publication de la CVE (par exemple CVE-2025-24813 : version 10.1.35
  le 04/02/2025) ; la date de publication de la CVE n'est donc pas utilisée.
- Certaines versions corrigées indiquées par Trivy, comme Spring 6.0.13 ou 6.1.11, ne sont **pas publiques** (absentes
  de Maven Central : versions commerciales). Elles ne sont pas retenues.
- Liste complète : `s4-cvss9-v0.csv` (et `trivy-api-v0.json` pour le détail).

### 3.2 Client (`npm audit`) : 5 alertes CVSS ≥ 9, toutes avec un correctif disponible

| Alerte | CVE | Paquet | CVSS | Versions touchées | Version corrigée | Correctif sorti le | Plus d'un mois au 07/12/2026 ? |
|---|---|---|---|---|---|---|---|
| GHSA-wf6x-7x77-mvgw | CVE-2026-29063 | immutable | 9.8 | ≥ 4.0.0-rc.1 < 4.3.8 | 4.3.8 | 2026-03-03 | oui |
| GHSA-cpq7-6gpm-g9rc | CVE-2025-9287 | cipher-base | 9.1 | ≤ 1.0.4 | 1.0.5 | 2024-11-17 | oui |
| GHSA-jqcg-44mw-7w3h | CVE-2026-90711 | proxy-addr | 9.1 | ≥ 1.1.0 < 2.0.8 | 2.0.8 | 2026-09-15 | oui |
| GHSA-95m3-7q98-8xr5 | CVE-2025-9288 | sha.js | 9.1 | ≤ 2.4.11 | 2.4.12 | 2025-07-01 | oui |
| GHSA-v36f-rjg3-3v46 | CVE-2026-140004 | websocket-driver | 9.1 | < 0.8.0 | 0.8.0 | 2026-11-16 | **non** (21 jours) |

Sources des dates (relevées le 08/12/2026, par `scripts/s4_cvss9.py`) : alerte GitHub
(`api.github.com/advisories/<GHSA>`, champ `first_patched_version`) et date de publication de cette version dans le
registre npm (`https://registry.npmjs.org/<paquet>`, champ `time.<version>`).

65 alertes sur 261 n'ont **pas de score CVSS** dans le rapport `npm audit` : elles ne peuvent pas être classées
avec le critère du contrat.

### 3.3 Valeur v0 du critère

| Mesure | API | Client | Total |
|---|---|---|---|
| Vulnérabilités CVSS ≥ 9 avec un correctif disponible | 18 | 5 | **23** |
| … dont le correctif est sorti depuis plus d'un mois (au 07/12/2026, donc au plus tard le 07/11/2026) | 18 | 4 | **22** |

Ce total est calculé par `scripts/s4_cvss9.py` et vérifié par `scripts/analyse-wassim.sh` (comparaison avec
`s4-cvss9-v0.csv`).

## 4. Vulnérabilités sans délai de correction écrit

À v0, le projet n'a **aucun** document qui fixe un délai de correction : **toutes** les vulnérabilités trouvées
sont sans délai écrit.

Les deux parties sont comptées de la même façon, **en vulnérabilités (alertes uniques)** :
- API : 99 vulnérabilités (Trivy) ;
- client : 261 alertes uniques (`npm audit` ; les 155 du tableau 2 sont des **paquets** touchés, pas des alertes).

Total : **99 + 261 = 360**. Seuil v1 : 0. En v1, compter de la même façon (alertes uniques des deux côtés).

## 5. `bypassSecurityTrustHtml` (contournement de la protection XSS d'Angular)

| Mesure | Valeur v0 | Où |
|---|---|---|
| Appels **actifs** | **2** | `features/client/consultation/consultation.component.ts:95` ; `features/accountant/consultation-validation/in-progress-consultations/in-progress-consultations.component.ts:78` |
| Appels en commentaire | 6 | `accepted-requests`, `rejected-requests`, `validated-consultations` (2 chacun) |

Valeur conforme à celle lue dans le code lors de Define (2 actifs, 6 en commentaire). Seuil v1 : 0 actif.

## 6. Autre constat : deux versions de jjwt

`api/pom.xml` déclare **jjwt 0.11.5** (`jjwt-api`, `jjwt-impl`, `jjwt-jackson`, lignes 53–64) **et** l'ancien
artefact **jjwt 0.9.1** (ligne 75). Deux bibliothèques JWT de générations différentes cohabitent : risque de
confusion et ancienne version non maintenue. À traiter en Improve.

---

## 7. Interprétation

- Le seuil S4 n'est **pas atteint** à v0 : **22** vulnérabilités CVSS ≥ 9 ont un correctif publié depuis plus d'un
  mois (18 dans l'API, 4 dans le client). La 5e alerte du client (`websocket-driver`) a un correctif de 21 jours
  seulement : elle ne compte pas encore, mais elle comptera après le 16/12/2026.
- Côté API, presque toutes viennent de **Tomcat embarqué 10.1.19** et de **Spring 6.0 / Spring Security 6.1**,
  c'est-à-dire de la version de Spring Boot (3.1.10). Mettre à jour Spring Boot dans sa branche corrigerait une
  grande partie d'entre elles d'un coup.
- Côté client, les failles critiques sont dans des dépendances **indirectes**, surtout des outils de build ; 2 paquets
  (`piscina`, `tar`) ne se corrigent qu'avec une mise à jour **majeure** d'Angular.
- 2 appels actifs à `bypassSecurityTrustHtml` désactivent la protection XSS d'Angular sur du contenu affiché.

## 8. Limites

1. **Date du correctif :** ni Trivy ni `npm audit` ne donnent la date de sortie de la version corrigée. Elle est
   relue en ligne par `scripts/s4_cvss9.py` : date de dépôt du `.pom` sur Maven Central (en-tête `Last-Modified`)
   pour l'API, date de la version dans le registre npm pour le client. Une version absente de Maven Central n'est
   pas comptée comme correctif public.
2. La « première version corrigée » peut être dans une autre branche que celle utilisée (par exemple Tomcat 11.0.x
   pour un projet en 10.1.x) : elle prouve que le correctif existe, pas qu'il s'installe sans mise à jour majeure.
3. Les résultats dépendent de la base de vulnérabilités du jour du scan : en v1, noter la date de la base et
   comparer avec prudence.
4. `npm audit` compte aussi les dépendances de développement (outils de build), qui ne sont pas livrées dans
   l'application en production.
