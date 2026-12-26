# Action 26 : essai de reconstruction par un tiers (fiche à remplir pendant l'essai)

**Critère de l'énoncé (§4.6) :** un tiers reconstruit l'environnement d'exécution et l'environnement de mesure **sans
poser de question**. Cible : **0 question**.

**Règles de l'essai.**
- Le tiers est un autre membre de l'équipe, sur son propre PC : **Wassim**. Il utilise la branche de la PR
  `feature/26-iac`, **avant sa fusion** : les corrections entrent dans la même PR.
- **Écart à noter :** Wassim connaissait déjà l'environnement Docker de v0 (il l'a mis en place à la phase Measure :
  `compose.yaml`, service `analyse`, voir `docs/IA.md`, 08/12/2026). Ce n'est donc pas un tiers qui découvre
  l'environnement : même réussi, l'essai ne prouve pas que le guide suffit à quelqu'un qui ne le connaît pas.
- Il ne lit que `infra/README.md`. Firas observe et note, sans aider. Une question posée est notée telle quelle, puis
  Firas y répond (l'essai continue).
- Avant de commencer : aucun dossier `domiaffaire-devops` et aucune image DomiAffaire sur le poste
  (`docker images | grep domiaffaire` ne renvoie rien). **Pas respecté** : des images DomiAffaire étaient déjà là
  (voir « Poste »).
- Chaque sortie de commande est copiée dans `docs/improve/captures/firas/26-<n°>-<étape>.txt`, sans secret.

**D'où viennent les résultats.** Tout vient de ce que Wassim a transmis (`resultats-wassim.md`, 4 fichiers `.txt`,
et des lignes de sa première sortie, transmises par Firas). Il y a deux temps à ne pas confondre :
- **l'essai de la soirée, fait par Wassim** (étapes 1 à 3, l'arrêt de l'étape 4, puis 5 et 6), dans le terminal
  MSYS2 UCRT64 (bash 5.3.15 ; invite « ouert@wassim UCRT64 » jusqu'à 23:14:54) ; les sorties d'origine des étapes 2 et
  5 **n'ont pas été gardées** ;
- **les relances de 23:29 à 23:30, faites par Claude Code sur le PC de Wassim, à sa demande** (étapes 7, 5 et 4, dans
  cet ordre), avec le cache Docker du poste : leurs durées ne sont pas celles d'un premier lancement.

## Poste

| Champ | Valeur |
|---|---|
| Tiers | Wassim Ouertani |
| Date | 2026-12-26 |
| Système, mémoire | Windows 11, 13,9 Go de mémoire utilisable, 9,7 Gio pour Docker |
| Terminal | MSYS2 UCRT64 (bash 5.3.15) pour toutes ses commandes, jusqu'à 23:14:54 ; Firas lui a conseillé Git Bash (celui que demande `infra/README.md`, « Prérequis »), mais aucun passage à Git Bash n'est visible |
| `docker compose version` | 2.27.0-desktop.2 |
| `git --version` | 2.56.0.windows.1 |
| Branche et commit essayés (`git log -1 --oneline`) | `feature/26-iac`, `bb037a5` |
| Images DomiAffaire avant l'essai | **oui** : `domiaffaire-web` et `domiaffaire-analyse` (8 déc.), images de staging locales (18 déc.), images GHCR `1.0.120` (26 déc.). La fiche n'en demande aucune : **le poste n'était pas vierge** |

## Étapes

| N° | Étape (`infra/README.md`) | Début | Fin | Résultat attendu obtenu ? | Preuve |
|---|---|---|---|---|---|
| 1 | Clone (`git clone`, `cd`) | non transmis | non transmis | oui : étape faite par Wassim | non transmise |
| 2 | `bash infra/provisionner.sh actuelle` | 21:08 (démarrage des conteneurs, horodatage Docker) | non transmis (conteneurs arrêtés à 22:49) | **essai de Wassim : non prouvé**, sortie d'origine non gardée. Relance par Claude Code à 23:30:21-23:30:47 : « Smoke test réussi : 4 contrôles sur 4 », code 0 | [`26-4-actuelle-relance.txt`](../captures/firas/26-4-actuelle-relance.txt) (relance) |
| 3 | Inscription et connexion dans le navigateur | non transmis | non transmis | compte CLIENT créé à 22:47:39 sur la version actuelle (v0 n'a démarré qu'à 22:51) ; capture de 22:48. Nom et prénom dans le profil : **non confirmés** | capture non commitée (données personnelles) |
| 4 | `bash infra/provisionner.sh actuelle --arret`, puis relance : compte toujours là | arrêt : conteneurs arrêtés à 22:49 | 23:32 | arrêt fait par Wassim, avant `mesure` : « ok     : arrêté ; relancer : bash infra/provisionner.sh actuelle ». La relance **n'avait pas été faite pendant l'essai de Wassim** : seule elle a été faite par Claude Code, à 23:30 : le compte CLIENT créé à 22:47:39 est toujours en base (1 compte, vu dans MongoDB) ; Wassim s'y est connecté à 23:32 (« Login successful », capture) | [`26-4-actuelle-relance.txt`](../captures/firas/26-4-actuelle-relance.txt) ; capture non commitée (données personnelles) |
| 5 | `bash infra/provisionner.sh v0` | 22:51 (démarrage des conteneurs) | non transmis | oui, vu par `mesure` pendant l'essai de Wassim : « ok     : v0 déjà lancée (projet domiaffaire) », packs HTTP 200, `<app-root>` (sortie d'origine de l'étape 5 elle-même non gardée). Relance par Claude Code à 23:29:41-23:30:18 : packs 200 et `<app-root>`, code 0 ; puis `v0 --arret` à 23:30:18-23:30:21, code 0 | [`26-5-v0-relance.txt`](../captures/firas/26-5-v0-relance.txt), [`26-5-v0-arret.txt`](../captures/firas/26-5-v0-arret.txt) (relances) |
| 6 | `bash infra/provisionner.sh mesure` (mot de passe SonarQube choisi par le tiers) | 22:56 | 23:12 | **non : ÉCHEC.** Premier lancement refusé : « ÉCHEC : SONAR_ADMIN_PASSWORD ne suit pas les règles de SonarQube (12 caractères ou plus, dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial) ; valeur non affichée ». Relance acceptée : « ok     : SONAR_ADMIN_PASSWORD donné (non affiché) ». Les mesures sont allées au bout : « ok     : docs/mesures inchangé », puis « DIFFÉRENT  ISO 5055 valeur retenue », puis « ÉCHEC : au moins une mesure v0 n'est plus identique ». Lignes « DIFFÉRENT » du journal : `S4 npm audit` et `S4 Trivy` (permises) et **`ISO 5055 valeur retenue`** (non permise, voir plus bas) | [`26-6-mesure.txt`](../captures/firas/26-6-mesure.txt) (journal partiel, pris dans `resultats-wassim.md`) |
| 7 | `bash infra/provisionner.sh mesure --arret` | 23:29:36 | 23:29:41 | oui, code 0 : fait par **Claude Code** (relance). Pendant l'essai de Wassim : non transmis | [`26-7-arret.txt`](../captures/firas/26-7-arret.txt) |

**Étape 6 : l'écart ISO 5055.**
- API : **44 problèmes au lieu de 48** (Fiabilité 42 au lieu de 46). Client : identique (17).
- Absents : 4 `java:S3655` dans `DomiAffaireServiceImpl.java`, lignes **366, 1468, 1483 et 1503**. Lignes `java:S3655`
  trouvées : 422, 481, 574, 975, 1000, 1079. `java:S2259` (36) et `java:S2589` (2) : mêmes nombres. Même nombre de
  lignes de code (5 581).
- Seule la ligne 366 était déjà connue comme variable d'une analyse à l'autre
  ([`iso5055-v0.md`](../../mesures/v0/iso5055/iso5055-v0.md), [`partie-ines.md`](../../control/partie-ines.md) §2.2).
  Les 3 autres sont nouvelles. **La cause n'est pas prouvée.**
- Règle de `bilan_mesures` : seuls `S4 npm audit` et `S4 Trivy` sont des écarts permis ; tout autre « DIFFÉRENT » fait
  échouer `mesure`. Vérifié par Claude, sans Docker : la fonction `bilan_mesures` du script, lancée sur ce journal, rend
  « ÉCHEC » (code 1) et ne liste que `ISO 5055 valeur retenue`.
- **Décision de Firas : garder l'échec.** Ni `docs/mesures/v0`, ni `bilan_mesures`, ni la liste des écarts permis ne
  changent. Pourquoi : accepter cet écart cacherait une variation qu'on ne sait pas expliquer. Limite : cette valeur
  ISO 5055 (hors contrat qualité) n'est pas parfaitement reproductible d'une analyse à l'autre. Suite : refaire
  plusieurs analyses du même code (`v0-baseline`) et comparer les lignes `java:S3655` trouvées.

## Aide reçue et questions posées

| N° | Étape | Question ou aide (texte exact) | Réponse de Firas | Correction faite (fichier, commit) |
|---|---|---|---|---|
| 1 | 2 | aide reçue : Firas a conseillé à Wassim d'utiliser Git Bash (au lieu du terminal MSYS2 UCRT64) et de passer à l'étape 2 ; texte exact non transmis ; aucun passage à Git Bash n'est visible | — | aucune (`infra/README.md` demande déjà Git Bash) |
| — | — | questions posées par Wassim : **non transmis** (Wassim n'a pas encore répondu) | | |

## Blocages et corrections

| Étape | Ce qui a bloqué (message exact) | Correction (`infra/README.md` ou `infra/provisionner.sh`, commit) |
|---|---|---|
| 6 | premier lancement refusé : « ÉCHEC : SONAR_ADMIN_PASSWORD ne suit pas les règles de SonarQube (12 caractères ou plus, dont 1 majuscule, 1 minuscule, 1 chiffre et 1 caractère spécial) ; valeur non affichée » ; relance acceptée | aucune : le script a fait ce qui était prévu |
| 6 | « DIFFÉRENT  ISO 5055 valeur retenue », puis « ÉCHEC : au moins une mesure v0 n'est plus identique » | aucune, par décision de Firas (voir « Étape 6 ») |

## Bilan

| Mesure | Valeur | Cible |
|---|---|---|
| Questions posées | non transmis ; une aide reçue de Firas (Git Bash, passer à l'étape 2) | 0 |
| Étapes réussies | faites par Wassim d'après les sorties transmises : 1 (clone), 3 (compte créé à 22:47:39, nom et prénom non confirmés), 5 (v0 contrôlée par `mesure`) ; 2 : conteneurs démarrés, sortie d'origine non gardée ; 4 : arrêt fait par Wassim, relance faite par Claude Code (code 0), connexion de Wassim à 23:32 ; 7 : faite par Claude Code (code 0) ; 6 : **échec** | 7 / 7 |
| Durée totale | non transmise | — |
| Critère atteint ? (0 question et 7 étapes réussies) | **non** : étape 6 en échec, questions non transmises, une aide reçue, relance de l'étape 4 et étape 7 faites par Claude Code, poste non vierge | oui |
