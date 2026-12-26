# Fiche de l'observateur

Une fiche par participant. Protocole complet : `protocole.md`. Ne pas montrer cette fiche au participant.

Version : ☐ v0 ☐ v1 (numéro déployé : ________)   Participant : P____   Date : ____ /____ /________

## Avant chaque participant

- [ ] L'application répond sur http://localhost:4200 ; `bash scripts/donnees-demo.sh v0` (ou `staging`) finit sans échec.
- [ ] Nouvelle fenêtre de navigation privée, toujours le même navigateur, zoom 100 %, page d'accueil ouverte.
- [ ] Dossier `documents-fictifs` copié sur le bureau, `fiche-participant.md` affichée ou imprimée, chronomètre à zéro.
- [ ] Le participant n'a jamais utilisé DomiAffaire, n'est pas de l'équipe et n'a pas fait de session sur l'autre version.

## Résultats

| Tâche | Réussie quand | seul | difficulte | aide | echec | non_essayee |
|---|---|---|---|---|---|---|
| C1 | le participant est connecté (son prénom est affiché dans le menu) | ☐ | ☐ | ☐ | ☐ | ☐ |
| C2 | « Domiciliation Request Sent Successfully » s'affiche | ☐ | ☐ | ☐ | ☐ | ☐ |
| C3 | il annonce l'état de sa demande : en cours (`IN_PROGRESS`) | ☐ | ☐ | ☐ | ☐ | ☐ |

- `seul` : sans erreur ni longue hésitation. `difficulte` : réussie sans aide, après une erreur ou une hésitation.
- `aide` : dès que l'observateur donne une indication, même petite. `echec` : abandon, ou tâche fausse.
- Si C1 échoue, l'observateur connecte le participant pour qu'il puisse essayer C2 ; C1 reste `echec`.

**Temps de C2 : ________ secondes.**
Départ : clic sur le menu ou le bouton de domiciliation. Arrêt : message de confirmation, **en haut à droite, affiché
5 secondes seulement**. Ne pas arrêter le chronomètre pendant une hésitation. Si C2 est `aide`, `echec` ou
`non_essayee`, laisser la case vide dans le fichier CSV.

Remarques (où il hésite, ce qu'il dit) : ______________________________________________

## Après

- [ ] SUS rempli par le participant seul : 10 réponses, aucune vide.
- [ ] Une ligne ajoutée dans `resultats-v0.csv` ou `resultats-v1.csv`, telle quelle, même si le résultat est mauvais.
