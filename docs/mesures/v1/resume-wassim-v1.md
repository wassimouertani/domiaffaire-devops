## Mesure v1 de S3 et S4 : `v1-final` = `a9c3044`, le 2026-12-26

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
