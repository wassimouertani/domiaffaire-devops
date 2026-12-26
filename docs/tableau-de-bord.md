# Tableau de bord qualité (§5.5)

Une ligne par métrique : valeur à `v0-baseline`, valeur après les actions, cible et justification. Chaque membre
ajoute ses lignes. Aucune valeur n'est écrite si elle n'a pas été mesurée : la colonne « v1 » donne le commit de la
mesure ; la re-mesure sur `v1-final` se fait à la phase Control.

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
| Portabilité (installabilité) | Lancement de l'application par `docker compose up` | non : MongoDB installé à la main, aucun fichier compose | oui sur le poste de Firas (smoke test 4/4, données gardées après `down` puis `up`) | `docker compose up` sur un poste vierge | Pas encore. Runner GitHub vierge : `bash infra/provisionner.sh actuelle` réussi (smoke test 4/4, run [52000138066](https://github.com/wassimouertani/domiaffaire-devops/actions/runs/52000138066), action 26). En local, sur le poste de Firas, **avec son cache Docker déjà présent** (pas un poste vierge), commit `1e88ff3` : `actuelle`, relance, arrêt, `v0` et arrêt de `v0` réussis, code 0 (smoke test 4/4 ; v0 : route publique 200 et `<app-root>` ; volumes gardés ; [26-local-1 à 26-local-5](improve/captures/firas/26-local-1-actuelle.txt)). Essai par un tiers (Wassim, commit `bb037a5`, [fiche](improve/iac/fiche-essai-tiers.md)) commencé : étape 1 (clone) réussie, étapes 2 à 7 en attente |
