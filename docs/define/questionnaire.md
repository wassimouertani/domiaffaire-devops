# Questionnaire de recueil — DomiAffaire

Outil : Google Forms. Réponses brutes : `docs/mesures/v0/questionnaire-reponses.csv` (export de la feuille de réponses,
anonyme : aucun nom ni adresse n'est demandé).

**Objectif (PDF §III.1.1) :** savoir à qui sert l'application, quelles tâches les utilisateurs accomplissent et ce qui
les gêne, et **alimenter le modèle de qualité à l'utilisation** du contrat (`docs/contrat-qualite.md` §4, ISO/IEC 25019:2023). Chaque
question est reliée à une mesure du contrat ou à un usage précis (section 4).

## 1. Règles de rédaction appliquées

- **Une question = une seule idée**, formulée de façon **neutre** (« la vitesse d'affichage était… » et non « les
  pages étaient-elles trop lentes ? »).
- **Échelles d'opinion paires (1 à 4)** pour Q5, Q10, Q11 et Q12, étiquetées aux deux extrémités : pas de point
  milieu, le répondant doit se positionner (choix forcé), ce qui évite les réponses « neutres » par défaut.
- **Résultat de chaque tâche** donné par le testeur (grille Q3, Q4b), avec une colonne « Réussie avec l'aide de
  l'observateur » pour distinguer l'aide reçue ; l'observateur note l'appareil (O1) et ses remarques (O5).
- **Questions obligatoires seulement là où une mesure en dépend**, réponses libres facultatives.
- **Questionnaire court** (15 questions sur 4 pages) : environ 5 minutes après le test.
- **Le même formulaire avant et après :** les mêmes questions sont posées pour la campagne `v0-baseline` et pour
  `v1-final` (staging).
- **Pré-test** sur une personne hors équipe avant diffusion ; on corrige les formulations ambiguës, puis on fige.

## 2. Protocole de passation

- **Cible :** au moins **5 répondants** (objectif 8), des étudiants d'une autre équipe placés en situation (autorisé
  par l'énoncé). Aucun nom ni code n'est demandé.
- **Matériel préparé par l'équipe :**
  - l'application qui tourne dans le même environnement Docker pour v0 (construite depuis le tag `v0-baseline`) et
    pour v1 (staging) ;
  - un dossier de **documents fictifs** pour la demande de domiciliation (CIN, statuts, extrait RNE… en PDF, sans
    aucune donnée réelle) ;
  - un compte **comptable** de test déjà créé (jamais de vrai mot de passe dans le dépôt).
- **Déroulé :**
  1. l'observateur remplit O1 (appareil) en page 1 ;
  2. le testeur fait le **scénario commun (espace client)**, puis **un profil supplémentaire** (visiteur, comptable,
     étudiant ou startuppeur) ; les testeurs de v1 sont différents de ceux de v0, de profil comparable (effet
     d'apprentissage) ;
  3. l'observateur **n'aide que si le testeur est bloqué** ;
  4. le testeur remplit le formulaire ; l'observateur termine par la page « Fin » (O5).

## 3. Contenu du formulaire (4 pages)

### Page 1 — Avant le test
- Texte d'accueil : but du test, durée, anonymat, données utilisées seulement pour le projet.
- Consentement : j'accepte de participer à ce test anonyme. *(case à cocher, obligatoire)*
- **O1** Appareil utilisé (rempli par l'observateur) : ordinateur / tablette / téléphone *(obligatoire)*
- **Q1** Avez-vous déjà fait une démarche administrative d'entreprise en ligne ? *(jamais / 1 ou 2 fois / souvent, obligatoire)*
- **Q2** Connaissiez-vous DomiAffaire avant ce test ? *(oui / non, obligatoire)*

### Page 2 — Tâches réalisées
Grilles obligatoires. Colonnes : Réussie seul(e) · Réussie avec difficulté · Réussie avec l'aide de l'observateur ·
Non réussie · Non essayée.

**Q3 Scénario commun : espace client** (tous les testeurs)

| Ligne | Tâche |
|---|---|
| C1 | Créer un compte client puis se connecter |
| C2 | Déposer une demande de domiciliation (pack, informations, documents) |
| C3 | Retrouver sa demande et suivre son état |

**Q4** Quel profil supplémentaire avez-vous testé ? *(visiteur / comptable / étudiant / startuppeur / aucun, obligatoire)*
Étudiant ou startuppeur : personne qui se renseigne pour créer son entreprise.

**Q4b Tâches du profil supplémentaire** (une seule grille, pas d'embranchement : le testeur répond « Non essayée »
pour les tâches qui ne sont pas de son profil)

| Ligne | Tâche | Profil |
|---|---|---|
| P1 | Consulter et comparer les packs proposés | visiteur, étudiant, startuppeur |
| P2 | Trouver une réponse dans la FAQ | visiteur, étudiant, startuppeur |
| P3 | Trouver les documents nécessaires à la création d'une entreprise | étudiant, startuppeur |

Le profil comptable n'a pas de ligne dans Q4b : ses tâches sont décrites dans les remarques (Q9, O5).

### Page 3 — Votre avis
Texte d'aide : « Répondez spontanément, sans trop réfléchir. »

*Rapidité*
- **Q5** Globalement, la vitesse d'affichage des pages était : 1 très lente … 4 très rapide *(obligatoire)*
- **Q6** Une page vous a-t-elle fait attendre au point de vous gêner ? *(oui / non, obligatoire)*
- **Q7** Si oui, laquelle ou lesquelles ? *(cases : accueil / packs, connexion, inscription, formulaire de demande de
  domiciliation, mes demandes de domiciliation, blog, autre)*

*Bon fonctionnement*
- **Q8** Pendant le test, avez-vous rencontré : *(cases, obligatoire)* message d'erreur · page blanche ou incomplète ·
  page qui ne finit pas de charger · bouton ou action sans effet · information envoyée qui n'apparaît pas ensuite ·
  déconnexion inattendue · aucun de ces problèmes
- **Q9** Si oui, où et que faisiez-vous ? *(texte libre)*
- **Q10** Après avoir envoyé une demande, je savais clairement si elle avait bien été enregistrée : 1 pas du tout
  d'accord … 4 tout à fait d'accord *(obligatoire)*

*Confiance*
- **Q11** Je ferais confiance à DomiAffaire pour conserver les documents de mon entreprise : 1 … 4 *(obligatoire)*

*Satisfaction (4 énoncés adaptés du SUS)* — **Q12** *(obligatoire)* grille 1 (pas du tout d'accord) … 4 (tout à fait d'accord) :
1. Je pense que j'aimerais utiliser DomiAffaire fréquemment. *(positif — SUS 1)*
2. Je pense que j'aurais besoin de l'aide d'un technicien pour pouvoir utiliser DomiAffaire. *(négatif — SUS 4)*
3. Je me suis senti(e) très en confiance en utilisant DomiAffaire. *(positif — SUS 9)*
4. J'ai trouvé DomiAffaire inutilement complexe. *(négatif — SUS 2)*

*Voix du client*
- **Q13** Qu'est-ce qui vous a le plus gêné ?
- **Q14** Qu'avez-vous apprécié ?
- **Q15** Si vous pouviez changer une seule chose, laquelle ?

### Page 4 — Fin (observateur)
Texte : « Merci ! Rendez l'appareil à l'observateur pour cette dernière page. »
- **O5** Remarques de l'observateur *(texte libre)*

## 4. Lien avec le contrat de qualité et calcul

| Question | Caractéristique (ISO/IEC 25019) | Mesure du contrat | Calcul |
|---|---|---|---|
| Q3, Q4b | Utilisabilité (efficacité) | U1 : % de tâches réussies sans aide | « Réussie seul(e) » + « Réussie avec difficulté » ÷ tâches essayées (hors « Non essayée ») |
| — | Utilisabilité (efficience) | U2 : temps de la tâche C2 | **pas de question dans ce formulaire** : le temps n'a pas été relevé (voir les limites) |
| Q12 | Utilisabilité (satisfaction) | indicateur de satisfaction v0 (voir la limite ci-dessous) | énoncés 1 et 3 : réponse − 1 ; énoncés 2 et 4 : 4 − réponse ; somme ÷ 12 × 100 |
| Q11 | Sécurité perçue | indicateur de suivi | moyenne des réponses (1–4) |
| Q5–Q7 | Rapidité perçue | information | moyenne Q5 ; pages les plus citées (Q7) |
| Q8–Q10 | Défaillances perçues | information | % de répondants citant au moins un problème ; types les plus cités |
| Q13–Q15 | toutes (VOC) | — | regroupement des réponses par thème → actions (section 7) |
| Q1–Q2, O1 | profil | — | répartition, pour interpréter les résultats |

Les seuils U1, U2 et U3 sont ceux de `docs/contrat-qualite.md` §4. Q12 n'est pas le SUS standard (4 énoncés,
échelle 1–4) : son score n'est pas comparable au seuil SUS du contrat (U3).

## 5. Résultats bruts

`docs/mesures/v0/questionnaire-reponses.csv` : campagne v0 du 3 décembre 2026, 8 réponses, sans modification.

L'export contient aussi des colonnes vides (Q4b P4 à P7, O2 à O4) : ce sont des questions retirées du formulaire avant
sa diffusion, que la feuille de réponses garde. Aucun répondant ne les a vues.

## 6. Analyse (v0)

**Répondants :** 8 (cible ≥ 5 atteinte). Appareil : 6 ordinateurs, 1 tablette, 1 téléphone. Démarche en ligne déjà
faite : jamais 3, 1 ou 2 fois 3, souvent 2. Connaissaient DomiAffaire : 2. Profil supplémentaire : étudiant 2,
startuppeur 2, comptable 2, visiteur 1, aucun 1.

**U1 — tâches réussies sans aide :** 32 / 35 tâches essayées = **91 %**. Seulement « Réussie seul(e) » :
24 / 35 = 69 %.

| Tâche | Essayée | Réussie seul(e) | Avec difficulté | Avec aide | Non réussie |
|---|---|---|---|---|---|
| C1 Créer un compte et se connecter | 8 | 7 | 1 | 0 | 0 |
| C2 Déposer une demande de domiciliation | 8 | 3 | 3 | 1 | 1 |
| C3 Suivre sa demande | 7 | 6 | 1 | 0 | 0 |
| P1 Packs | 4 | 3 | 1 | 0 | 0 |
| P2 FAQ | 4 | 4 | 0 | 0 | 0 |
| P3 Documents de création d'entreprise | 4 | 1 | 2 | 1 | 0 |

C2 est la tâche la plus difficile : 2 échecs sans aide sur 8.

**U2 — temps de la tâche C2 :** **non mesuré.** Le formulaire ne contient pas de question sur le temps. Sans temps v0,
U2 ne peut pas être évalué : il faut une session v0 chronométrée avant de modifier le code.

**U3 — satisfaction (Q12) :** n = 8, moyenne **57 / 100**, médiane 67, minimum 8, maximum 92, écart type 29, erreur
type 10. Ce n'est pas un score SUS : il ne sert pas pour U3.

**Q11 — confiance :** moyenne 2,5 / 4 (4 réponses à 2, 4 réponses à 3, aucune à 4).

**Autres indicateurs :** Q5 vitesse perçue : moyenne 2,75 / 4. Q6 : 3 répondants sur 8 ont été gênés par une attente
(Q7 : formulaire de demande de domiciliation 2, inscription 1, blog 1). Q8 : 4 répondants sur 8 citent un problème
(page qui ne finit pas de charger, message d'erreur, bouton sans effet, page blanche, 1 fois chacun). Q10 (savoir si
la demande est enregistrée) : moyenne 2,75 / 4.

**Thèmes des réponses libres (Q13–Q15, O5) :**
- Formulaire de domiciliation trop long, trop de documents (3).
- Affichage sur mobile (2).
- Bouton sans effet dans la liste des consultations, côté comptable (2).
- Erreur à l'envoi de la demande de domiciliation (1).
- Page blanche ou chargement sans fin sur le blog (2).
- Points positifs : FAQ utile (2), rapidité (2), menu simple (2), packs clairs (1), design (1).
- Observateurs : expérience utilisateur à améliorer (4 remarques).

**Limites de la campagne v0 :**
- Le temps de la tâche C2 n'a pas été relevé (pas de question dans le formulaire).
- Q12 contient 4 énoncés adaptés du SUS (échelle 1–4), alors que U3 demande le SUS standard (10 questions, 1 à 5).
- Une session complémentaire sur v0 (nouveaux testeurs, C2 chronométrée, SUS standard) est donc nécessaire avant de
  modifier le code ; sans elle, U2 et U3 n'ont pas de valeur v0.
- Le profil comptable n'a pas de tâche dans Q4b : ses 2 testeurs ne comptent dans U1 que pour C1–C3.
- 3 paires de réponses sont très proches (même profil, mêmes réponses libres) : le poids des thèmes concernés
  (brouillon, version mobile, bouton sans effet) est peut-être surestimé.
- 8 répondants : les pourcentages sont indicatifs (un répondant = 12,5 points).

## 7. Actions tirées des retours

| Retour (thème) | Nb de répondants | Caractéristique | Action | Métrique de suivi |
|---|---|---|---|---|
| Bouton sans effet dans la liste des consultations | 2 | Défaillance perçue (affecte U1) | Reproduire en Measure ; si le défaut est confirmé, correction (`fix`) | Q8, U1 |
| Erreur à l'envoi de la demande de domiciliation | 1 | Défaillance perçue (affecte U1, U2) | Reproduire en Measure ; correction si confirmé | U1 (tâche C2) |
| Page blanche ou chargement sans fin sur le blog | 2 | Défaillance perçue | Reproduire en Measure ; correction si confirmé | Q8 |
| Formulaire long, trop de documents ; brouillon | 3 | — | Hors périmètre : changer les règles métier ou ajouter un brouillon serait une nouvelle fonctionnalité (interdit) | — |
| Affichage mobile | 2 | — | Hors périmètre (pas de nouvelle fonctionnalité) ; noté comme limite | — |
| Confiance moyenne (2,5 / 4) | 8 | Sécurité perçue | Corrections S1–S4 ; comparer Q11 en v1 | Q11 |
