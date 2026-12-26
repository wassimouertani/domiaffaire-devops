# Tableau de bord qualité (§5.5)

Une ligne par métrique : valeur à `v0-baseline`, valeur après les actions, cible et justification. Chaque membre
ajoute ses lignes. Aucune valeur n'est écrite si elle n'a pas été mesurée : la colonne « v1 » donne le commit de la
mesure ; la re-mesure sur `v1-final` se fait à la phase Control.

## Firas Chabouh

| Caractéristique ISO | Métrique | v0-baseline | v1 | Cible | Cible atteinte ? (avec justification) |
|---|---|---|---|---|---|
| Portabilité (installabilité) | Taille de l'image de l'API : étape de build seule → image finale | aucune image : pas de Dockerfile dans le dépôt (audit DevOps) | 754,8 → 241,1 Mo (−68,1 %), exécution alpine ; commit `0cdbdb0` | taille avant / après relevée (pas de seuil chiffré au plan d'action) | Oui : build multi-étapes, JRE alpine (action 15). Avec l'image d'exécution de v0 (jammy) : 327,5 Mo ([détail](improve/conteneurisation/taille-images.md)) |
| Portabilité (installabilité) | Taille de l'image du client : étape de build seule → image finale | aucune image : pas de Dockerfile dans le dépôt | 1437,7 → 131,9 Mo (−90,8 %), build de production ; commit `0cdbdb0` | taille avant / après relevée (pas de seuil chiffré) | Oui : build multi-étapes, nginx alpine (action 15) |
| Portabilité (installabilité) | Lancement de l'application par `docker compose up` | non : MongoDB installé à la main, aucun fichier compose | oui sur le poste de Firas (smoke test 4/4, données gardées après `down` puis `up`) | `docker compose up` sur un poste vierge | Pas encore : essais faits avec le cache Docker du poste de Firas ; l'essai sur le PC d'un autre membre se fera avec l'action 26 |
