# Qualité en usage : protocole des sessions v0 et v1 (action 25)

Mesures U1, U2 et U3 du contrat qualité (§5). Défaut mesuré : U1 = 91 % (32 / 35) au questionnaire, U2 et U3 sans
valeur v0 (le temps et le SUS n'étaient pas dans le formulaire, voir `docs/define/questionnaire.md` §6).
Cause : pas d'environnement stable pour des sessions comparables (H7).

## Ce qui est mesuré

| ID | Mesure | Cible v1 | Calcul |
|---|---|---|---|
| U1 | % de tâches C1, C2, C3 réussies sans aide | **≥ 78 %** [SAURO-T] | (« seul » + « avec difficulté ») / tâches essayées |
| U2 | Temps de la tâche C2 (déposer une demande de domiciliation) | **pas de hausse significative** v0 → v1 | test t de Welch unilatéral sur le logarithme des temps, α = 0,05 |
| U3 | Score SUS (10 questions de Brooke, réponses 1 à 5) | **moyenne v1 ≥ 68** et **pas de baisse significative** | score SUS standard ; test t de Welch unilatéral, α = 0,05 |

Le calcul est fait par `scripts/qualite_usage.py` (bibliothèque standard Python) :

```bash
python scripts/qualite_usage.py docs/improve/qualite-usage/resultats-v0.csv docs/improve/qualite-usage/resultats-v1.csv
```

## Environnements (décrits en code)

| Session | Application | Commande |
|---|---|---|
| v0 | code du tag `v0-baseline`, jamais modifié | `docker compose --env-file .env --env-file infra/env/v0.env up --build -d` (le `compose.yaml` construit l'API et le client depuis le tag, avec les paramètres de `infra/env/v0.env`) |
| v1 | version livrée sur le staging | staging déployé par le pipeline de livraison (action 16) |

Sans fichier `.env`, si `JWT_SECRET` est défini sur le poste : `docker compose --env-file infra/env/v0.env up --build -d`.
Attention : depuis l'action 15, `docker compose up` seul lance la version actuelle, pas v0.

La session v0 peut donc se faire à tout moment, même après les modifications du code : elle utilise toujours le tag.
Les deux sessions utilisent le même poste, le même navigateur et le même jeu de données de départ.

Jeu de données : `scripts/donnees-demo.sh`, même contenu sur les deux versions (1 administrateur, 3 packs, 4 questions
fréquentes). Sans lui, la base est vide et C2 est impossible (aucun pack à choisir). Le mot de passe de
l'administrateur vient de la variable `ADMIN_PASSWORD`, jamais du dépôt.

```bash
bash scripts/donnees-demo.sh v0 --vider        # avant la première session v0 (efface les données locales de v0)
bash scripts/donnees-demo.sh staging --vider   # avant la première session v1 (efface celles du staging local)
```

Entre deux participants, la même commande sans `--vider` vérifie que les données de départ sont intactes.

## Déroulé d'une session (environ 15 minutes par participant)

Supports : `fiche-participant.md` (tâches, valeurs à saisir, SUS) et `fiche-observateur.md` (résultats, chronomètre).
Tous les participants déposent la **même demande** : société en cours de création, 3 documents, pack Business. Le
formulaire change de longueur selon la forme juridique (2 à 6 documents) : sans ce choix fixe, les temps de C2 ne
seraient pas comparables.

1. **Accueil (1 min).** Lire au participant : « On teste l'application, pas vous. Faites comme si vous étiez seul.
   Je ne peux pas vous aider, sauf si vous êtes bloqué et que vous le demandez. »
2. **Tâches, dans cet ordre** (énoncés de `docs/define/questionnaire.md`, Q3) :
   - C1 : créer un compte client puis se connecter ;
   - C2 : déposer une demande de domiciliation (pack, informations, documents) ; **chronométrée** : départ quand le
     participant clique sur la page de domiciliation, arrêt quand le message de confirmation s'affiche ;
     le temps n'est retenu que si C2 est réussie sans aide (`seul` ou `difficulte`) ;
   - C3 : retrouver sa demande et suivre son état.
3. **Résultat de chaque tâche**, noté par l'observateur : `seul`, `difficulte` (réussie seul après une hésitation
   ou une erreur), `aide` (réussie avec l'aide de l'observateur), `echec`, `non_essayee`.
4. **SUS (2 min)** : les 10 affirmations standard de Brooke, réponses de 1 (pas du tout d'accord) à 5 (tout à fait
   d'accord), remplies par le participant seul, juste après les tâches. Texte : version française validée (F-SUS,
   Gronier et Baudet, 2021).

Documents fournis au participant pour C2 : 3 PDF fictifs de moins de 1 Ko dans
`docs/improve/qualite-usage/documents-fictifs/` (CIN, dénomination, extrait RNE). Aucune vraie pièce d'identité.

## Participants

- Au moins 5 participants par version (même minimum que le questionnaire de la phase Define, [EXAM]).
- Personnes qui n'ont jamais utilisé DomiAffaire (pas les membres de l'équipe).
- Des participants différents en v0 et en v1, d'où le test de Welch (deux échantillons indépendants).

## Saisie des résultats

Copier `resultats-modele.csv` en `resultats-v0.csv` puis `resultats-v1.csv` : une ligne par participant
(participant anonymisé P01, P02…), séparateur `;`. Aucun nom, email ou autre donnée personnelle dans le dépôt.

## Limites

- Petits échantillons : le test t de Welch peut ne pas détecter une petite différence. Un résultat « pas de hausse
  significative » ne prouve pas l'égalité ; on le dit tel quel dans le chapitre Control.
- Le temps de C2 dépend aussi de la vitesse de saisie du participant ; le logarithme réduit l'effet des valeurs
  extrêmes (Sauro et Lewis, [QUX]).
- Après l'inscription, l'application demande de vérifier ses e-mails alors qu'elle n'en envoie aucun (v0 et v1). La
  fiche du participant le précise pour les deux versions : ce défaut n'est donc pas mesuré par C1.
