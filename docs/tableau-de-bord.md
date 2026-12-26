# Tableau de bord qualité (§5.5)

Une ligne par métrique : valeur à `v0-baseline`, valeur après les actions, cible et justification. Chaque membre
ajoute ses lignes. Aucune valeur n'est écrite si elle n'a pas été mesurée. Sauf mention d'un autre commit, la colonne
« v1 » donne la valeur mesurée sur le tag `v1-final` (`a9c3044`), le 26/12/2026.

## Firas Chabouh

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Maintenabilité (Analysabilité) | M3 `System.out` / `printStackTrace` dans l'API | 5 + 2 | 0 + 0 ; `26b4405`, run 52012303866 | 0 | Oui : appels retirés par le découpage de l'action 7 (`34aff65`) ; règles S106 et S4507 bloquantes depuis l'action 4 |
| Maintenabilité (Analysabilité) | M3 appels `console.*` dans le client | 152 | 0 ; `26b4405`, run 52012303866 | 0 | Oui : appels retirés (action 5), `no-console` bloquant sur tout le client |
| Maintenabilité (Analysabilité) | M3 complexité cognitive > 15 (API ; client) | 1 ; 1 | 0 ; 0 ; `26b4405`, run 52012303866 | 0 | Oui : 2 méthodes découpées (action 23), règle S3776 bloquante |
| Maintenabilité (Analysabilité) | M3 complexité cyclomatique > 20 (API ; client) | 0 ; 0 | 0 ; 0 ; `26b4405`, run 52012303866 | 0 | Oui, déjà atteint à v0 ; règle S1541 bloquante (pas de régression) |
| Maintenabilité (Modifiabilité) | M4 ratio de dette (API ; client) | 2,9 % ; 0,2 % (A) | 0,3 % ; 0,1 % (A) ; `26b4405`, run 52012303866 | < 5 % | Oui, déjà atteint à v0 ; baisse due à l'ensemble des actions, non répartie |
| Maintenabilité (Modifiabilité) | M4 `any` dans le code nouveau ou modifié | - | 6 ; `26b4405`, run 52012303866 | 0 | Non : code fusionné le 14/12, avant le contrôle ESLint du nouveau code (action 2) ; le typer oblige à typer les gabarits de 4 listes ([détail](control/partie-firas.md), 3.1) |
| Famille web | Build de production | échec (3 budgets de style) | réussi, 0 erreur ; `26b4405`, run 52012303866 | build réussi | Oui (action 8) ; 4 avertissements restent ([détail](control/partie-firas.md), 2.4) |
| Famille web | Lighthouse performance, accueil (pire page en v0) | 28 | 73 ; `26b4405`, poste | pas de seuil | Meilleure sur 1 seul passage par page ; gain non attribué à une action ([détail](control/partie-firas.md), 2.5) |
| Famille web | Erreurs dans la console, pages client (domiciliation ; blog ; espace client) | 10 ; 8 ; 8 | 0 ; 0 ; 0 ; `26b4405`, poste | pas de seuil | Oui : `TypeError` corrigées par les commits `b79cf25` et `cd5a79a` (action 5) ([détail](control/partie-firas.md), 2.5) |
| Famille web | Pages avec une violation axe critique | 5 / 5 | 5 / 5 | pas de seuil | Inchangé : aucune action ne visait l'accessibilité ([détail](control/partie-firas.md), 2.5) |
| Portabilité (installabilité) | Taille de l'image de l'API : étape de build seule → image finale | aucune image : pas de Dockerfile dans le dépôt (audit DevOps) | 754,8 → 241,1 Mo (−68,1 %), exécution alpine ; commit `0cdbdb0` | taille avant / après relevée (pas de seuil chiffré au plan d'action) | Oui : build multi-étapes, JRE alpine (action 15). Avec l'image d'exécution de v0 (jammy) : 327,5 Mo ([détail](improve/conteneurisation/taille-images.md)) |
| Portabilité (installabilité) | Taille de l'image du client : étape de build seule → image finale | aucune image : pas de Dockerfile dans le dépôt | 1437,7 → 131,9 Mo (−90,8 %), build de production ; commit `0cdbdb0` | taille avant / après relevée (pas de seuil chiffré) | Oui : build multi-étapes, nginx alpine (action 15) |
| Portabilité (installabilité) | Lancement de l'application par `docker compose up` | non : MongoDB installé à la main, aucun fichier compose | oui sur le poste de Firas (smoke test 4/4, données gardées après `down` puis `up`) | `docker compose up` sur un poste vierge | Pas encore. Runner GitHub vierge : `bash infra/provisionner.sh actuelle` réussi (smoke test 4/4, run [52000138066](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52000138066), action 26). En local, sur le poste de Firas, **avec son cache Docker déjà présent** (pas un poste vierge), commit `1e88ff3` : `actuelle`, relance, arrêt, `v0` et arrêt de `v0` réussis, code 0 (smoke test 4/4 ; v0 : route publique 200 et `<app-root>` ; volumes gardés ; [26-local-1 à 26-local-5](improve/captures/firas/26-local-1-actuelle.txt)). Essai par un tiers (Wassim, commit `bb037a5`, [fiche](improve/iac/fiche-essai-tiers.md)), sur un PC qui avait déjà des images DomiAffaire : `mesure` en **échec** (ISO 5055 de l'API : 44 au lieu de 48, cause non prouvée, écart gardé) ; sorties d'origine des étapes 2 et 5 non gardées ; relance de l'étape 4 et étape 7 faites par Claude Code ; questions posées non transmises. **Critère non atteint** |

## Ines Cherif

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Fiabilité | Couverture des lignes, `services` (JaCoCo) | 0 % | 90,4 % | ≥ 60 % | Oui : tests de l'action 12, puis tests ajoutés avec chaque changement ; seuil bloquant |
| Fiabilité | Tests (unitaires / intégration / en échec) | 0 / 0 / - | 226 / 22 / 0 | ≥ 5 / ≥ 2 / 0 | Oui (action 12, puis toute l'équipe) |
| Sécurité | S1 lectures interdites refusées | 0 / 4 | 4 / 4 | 4 / 4 | Oui : contrôle du propriétaire, lectures publiques fermées (action 11) |
| Sécurité | S2 modifications interdites refusées | 0 / 13 | 13 / 13 | 13 / 13 | Oui : contrôle du propriétaire sur les 13 routes (action 11) |
| Sécurité | Vulnérabilités SonarQube (API ; client hors thème) | 4 ; 3 | 0 ; 0 | 0 | Oui (actions 7, 10 et 24) ; 3 alertes restent dans le thème, code tiers compté à part ([détail](control/partie-ines.md), 2.1) |
| Sécurité | ISO 5055 Sécurité, occurrences (API ; client) | 2 ; 17 | 0 ; 15 | 0 nouvelle | Oui : contrôle bloquant à chaque PR (actions 19, 21), prouvé par le pipeline rouge |
| Maintenabilité | ISO 5055 Maintenabilité, occurrences (API ; client) | 2 ; 0 | 0 ; 0 | 0 nouvelle | Oui (actions 19, 21) |

## Rihab Gharbi

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Maintenabilité (Modularité) | M1 classes couplées à plus de 20 classes (S1200) | 4 | 0 | 0 | Oui : service découpé par domaine (action 7), règle bloquante (action 18) |
| Maintenabilité (Modularité) | M1 fichiers Java de plus de 750 lignes (S104) | 1 | 0 | 0 | Oui : `DomiAffaireServiceImpl` n'existe plus (action 7) |
| Maintenabilité (Modularité) | M1 classes avec plus de 7 niveaux d'héritage | 0 (max 3) | 0 (max 4) | 0 | Oui, déjà atteint à v0 ; contrôle bloquant (action 27) |
| Maintenabilité (Réutilisabilité) | M2 duplication du nouveau code (API ; client) | - | 1,2 % ; 0,9 % | ≤ 3 % | Oui (actions 6, 18) ; 2,4 % pour l'API sans compter les tests ([détail](control/partie-rihab.md), 2.2) |
| Maintenabilité (Réutilisabilité) | M2 duplication de tout le code (API ; client) | 8,8 % ; 10,0 % | 2,8 % ; 9,1 % | pas de seuil | Forte baisse dans l'API (action 20) ; peu de changement dans le client, non visé par une action ([détail](control/partie-rihab.md), 2.2) |
| Famille orientée objet | CBO, moyenne / max | 6,34 / 78 | 7,08 / 31 | pas de seuil | Maximum en baisse ; moyenne un peu plus haute à cause du découpage ([détail](control/partie-rihab.md), 2.3) |
| Famille orientée objet | WMC, moyenne / max | 6,50 / 206 | 3,51 / 30 | pas de seuil | En baisse (action 7) ([détail](control/partie-rihab.md), 2.3) |

## Wassim Ouertani

| Caractéristique | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Sécurité (Authenticité) | S3 secrets écrits en dur (Gitleaks) | 1 | 0 depuis v0 | 0 | Oui : code lu depuis l'environnement (action 9), contrôle bloquant (action 17). L'ancien code reste dans l'historique de v0, révoqué ([détail](control/partie-wassim.md), 2.1) |
| Sécurité (Authenticité) | S3 inscriptions comptables sans code valide refusées | 2 / 2 | 2 / 2 | 100 % | Oui : maintenu, rejoué à chaque PR (action 28) |
| Sécurité (Authenticité) | S3 jetons JWT mal signés ou expirés refusés | 3 / 3 | 3 / 3 | 100 % | Oui : maintenu, rejoué à chaque PR (action 28) |
| Sécurité (Résistance) | S4 CVSS ≥ 9 avec correctif depuis plus d'un mois (API ; client) | 18 ; 4 | 0 ; 0 | 0 | Oui, en CVSS v3.1 comme le demande le contrat (actions 3, 17) ; 8 alertes critiques en v4 seulement restent dans le client ([détail](control/partie-wassim.md), 2.2) |
| Sécurité (Résistance) | S4 vulnérabilités sans délai de correction écrit | 360 | 0 | 0 | Oui : 258 restantes, chacune avec son échéance (action 3) |
| Sécurité (Résistance) | S4 appels actifs à `bypassSecurityTrustHtml` | 2 | 0 | 0 | Oui (action 10) |
| Processus (DORA) | Fréquence de déploiement | ≈ 1 / mois (estimé) | 3,6 / mois | à chaque fusion sur `main` | Oui : 3 fusions, 3 déploiements automatiques (action 16), mais tous le même jour ([détail](control/partie-wassim.md), 3) |
| Processus (DORA) | Délai de mise en production, médiane | ≈ 2 semaines (estimé) | 11,9 jours | relevé dans les traces | Oui, relevé ; encore long, car les PR ont attendu la première livraison ([détail](control/partie-wassim.md), 3) |
| Processus (DORA) | Taux d'échec des changements | 25 % (1 / 4) | 0 % (0 / 3) | - | Pas de seuil ; pas de conclusion avec 3 déploiements |
| Processus (DORA) | Temps de rétablissement | < 1 h | 24 min (pipelines de `develop`) | - | Pas de seuil ; même niveau |
| Qualité en usage | U1 tâches réussies sans aide | 94,4 % (sessions) ; 91 % (questionnaire) | 93,3 % | ≥ 78 % | Oui ([détail](control/partie-wassim.md), 4) |
| Qualité en usage | U2 temps de C2, moyenne géométrique | 138 s | 163 s | pas de hausse significative | Oui (p = 0,40), à confirmer : 7 temps seulement ([détail](control/partie-wassim.md), 4) |
| Qualité en usage | U3 score SUS moyen | 53,3 | 64,0 | ≥ 68 | Non : formulaire de domiciliation à simplifier ([détail](control/partie-wassim.md), 4) |
