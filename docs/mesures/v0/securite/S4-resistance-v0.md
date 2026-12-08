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
| Client (Angular) | `npm audit` (npm **10.8.2**, Node 20.19.4), lit `package-lock.json` | `npm audit --json > …\npm-audit-v0.json` (dans `v0\web-client-07-06-2024`) | `npm-audit-v0.json` |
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

| CVE | Composant (version v0) | CVSS | Version corrigée | Publiée le |
|---|---|---|---|---|
| CVE-2025-24813 | tomcat-embed-core 10.1.19 | 10 | 10.1.35 | 2025-03-10 |
| CVE-2026-41293 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.55 | 2026-05-12 |
| CVE-2026-43512 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.55 | 2026-05-12 |
| CVE-2026-65905 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.58 | 2026-08-25 |
| CVE-2024-50379 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.34 | 2024-12-17 |
| CVE-2024-56337 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.34 | 2024-12-20 |
| CVE-2025-31651 | tomcat-embed-core 10.1.19 | 9.8 | 10.1.40 | 2025-04-28 |
| CVE-2026-47892 | spring-webflux 6.0.18 | 9.8 | 7.0.9 | 2026-08-27 |
| CVE-2026-47884 | spring-webmvc 6.0.18 | 9.8 | 7.0.9 | 2026-08-27 |
| CVE-2022-1471 | snakeyaml 1.33 | 9.8 | 2.0 | 2022-12-01 |
| CVE-2025-55754 | tomcat-embed-core 10.1.19 | 9.7 | 10.1.45 | 2025-10-27 |
| CVE-2026-43515 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.55 | 2026-05-12 |
| CVE-2026-55276 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.56 | 2026-06-29 |
| CVE-2026-65182 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.58 | 2026-08-25 |
| CVE-2026-68525 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.58 | 2026-08-25 |
| CVE-2025-66614 | tomcat-embed-core 10.1.19 | 9.1 | 10.1.50 | 2026-02-17 |
| CVE-2024-38821 | spring-security-web 6.1.8 | 9.1 | 6.1.11 | 2024-10-28 |
| CVE-2026-22732 | spring-security-web 6.1.8 | 9.1 | 6.5.9 | 2026-03-19 |

(La colonne « version corrigée » donne la version de la même branche quand elle existe ; liste complète dans
`trivy-api-v0.json`.)

### 3.2 Client (`npm audit`) : 5 alertes CVSS ≥ 9, toutes avec un correctif disponible

| Alerte | CVE | Paquet | CVSS | Versions touchées | Version corrigée | Correctif sorti le | Plus d'un mois au 07/12/2026 ? |
|---|---|---|---|---|---|---|---|
| GHSA-wf6x-7x77-mvgw | CVE-2026-29063 | immutable | 9.8 | ≥ 4.0.0-rc.1 < 4.3.8 | 4.3.8 | 2026-03-03 | oui |
| GHSA-cpq7-6gpm-g9rc | CVE-2025-9287 | cipher-base | 9.1 | ≤ 1.0.4 | 1.0.5 | 2024-11-17 | oui |
| GHSA-jqcg-44mw-7w3h | CVE-2026-90711 | proxy-addr | 9.1 | ≥ 1.1.0 < 2.0.8 | 2.0.8 | 2026-09-15 | oui |
| GHSA-95m3-7q98-8xr5 | CVE-2025-9288 | sha.js | 9.1 | ≤ 2.4.11 | 2.4.12 | 2025-07-01 | oui |
| GHSA-v36f-rjg3-3v46 | CVE-2026-140004 | websocket-driver | 9.1 | < 0.8.0 | 0.8.0 | 2026-11-16 | **non** (21 jours) |

Sources des dates (relevées le 08/12/2026) : alerte GitHub (`gh api advisories/<GHSA>` : CVE, versions, version
corrigée) et date de publication de la version corrigée dans le registre npm
(`https://registry.npmjs.org/<paquet>`, champ `time.<version>`).

65 alertes sur 261 n'ont **pas de score CVSS** dans le rapport `npm audit` : elles ne peuvent pas être classées
avec le critère du contrat.

### 3.3 Valeur v0 du critère

| Mesure | API | Client | Total |
|---|---|---|---|
| Vulnérabilités CVSS ≥ 9 avec un correctif disponible | 18 | 5 | **23** |
| … dont le correctif est sorti depuis plus d'un mois (au 07/12/2026) | 18 (voir limite 1) | 4 | **22** |

## 4. Vulnérabilités sans délai de correction écrit

À v0, le projet n'a **aucun** document qui fixe un délai de correction : **toutes** les vulnérabilités trouvées
sont sans délai écrit, soit **99 (API) + 155 (client) = 254**. Seuil v1 : 0.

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

1. **Date du correctif :** Trivy donne la date de publication de la CVE, pas celle de la version corrigée. On l'utilise
   comme approximation (le correctif sort en général au plus tard à la publication). Toutes les dates API sont
   antérieures au 27/08/2026, donc à plus d'un mois du 07/12/2026.
2. `npm audit` ne donne aucune date : pour les 5 alertes CVSS ≥ 9 du client, la date est celle de la publication de
   la version corrigée dans le registre npm (section 3.2), relevée à la main le 08/12/2026.
3. Les résultats dépendent de la base de vulnérabilités du jour du scan : en v1, noter la date de la base et
   comparer avec prudence.
4. `npm audit` compte aussi les dépendances de développement (outils de build), qui ne sont pas livrées dans
   l'application en production.
