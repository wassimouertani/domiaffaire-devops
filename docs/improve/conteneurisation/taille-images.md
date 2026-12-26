# Taille des images Docker, avant et après le build multi-étapes (action 15)

Mesure faite une fois, le 2026-12-26, sur le commit **`0cdbdb0`** (dernier commit de l'action 15 qui touche aux
Dockerfiles, fusionné par la PR #72), Docker 29.4.1. Commande, à la racine du dépôt (Git Bash) :

```bash
bash scripts/taille-images.sh
```

Sortie brute : [`captures/firas/15-2-taille-images.txt`](../captures/firas/15-2-taille-images.txt) (10 min 6 s,
code de sortie 0). Les Dockerfiles n'ont pas changé depuis ce commit : la mesure n'a pas été refaite.

| Image | Avant : étape de build seule | Après : image finale (multi-étapes) | Réduction | Images de base (build → exécution) |
|---|---|---|---|---|
| API, exécution jammy (v0) | 754,8 Mo | 327,5 Mo | −56,6 % | `maven:3.9-eclipse-temurin-17 → eclipse-temurin:17-jre-jammy` |
| API, exécution alpine (version actuelle, staging) | 754,8 Mo | 241,1 Mo | −68,1 % | `maven:3.9-eclipse-temurin-17 → eclipse-temurin:17-jre-alpine` |
| Client web (production) | 1437,7 Mo | 131,9 Mo | −90,8 % | `node:20.19.4-alpine → nginx:1.27-alpine` |

## Ce que mesurent « avant » et « après »

- **Avant** : l'étape de build construite seule (`docker build --target build`). C'est ce qu'on livrerait sans
  build multi-étapes : JDK, Maven, dépendances et sources pour l'API ; Node, `node_modules` et sources pour le client.
- **Après** : l'image finale, celle que construisent `compose.yaml` et `scripts/construire-images.sh` : le JAR sur un
  JRE seul pour l'API, les fichiers produits par Angular sur nginx pour le client.
- **Taille** : la taille décompressée, somme des couches données par `docker history --human=false`. Elle est la
  même avec le stockage overlay2 (runners GitHub) et avec celui de containerd (Docker Desktop récent).
  `docker image inspect --format {{.Size}}` n'est pas utilisé : avec containerd, il donne la taille compressée.
- **Mégaoctet** : 10^6 octets.

## Lecture

- Le build multi-étapes retire l'outillage de build de l'image livrée : −56,6 % pour l'API avec la même image
  d'exécution que v0 (jammy), −90,8 % pour le client.
- L'image d'exécution alpine retire encore 86,4 Mo à l'API (327,5 → 241,1 Mo, −26,4 %). Spring Boot 4 y démarre :
  smoke test 4/4 dans le job « essai » de `cd.yml` (PR #72) et en local (essai 3 de la PR de suite).
- v0 garde jammy (`infra/env/v0.env`), pour ne pas changer l'environnement des mesures v0.
- L'étape de build de l'API ne dépend pas de l'image d'exécution : un seul « avant » pour les deux lignes de l'API.
