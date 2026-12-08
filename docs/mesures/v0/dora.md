# DORA — mesures v0 (métriques de processus)

Responsable : Wassim Ouertani. Version mesurée : tag `v0-baseline` (commit `84216f3`). Date : 08/12/2026.

## 1. Sources et méthode

- **Dépôt Git** : `git log v0-baseline` ne contient qu'**un seul commit**. L'historique de développement d'origine
  n'est pas dans le dépôt : il ne permet de calculer aucun indicateur.
- **Aucun outil de déploiement** à v0 : pas de CI/CD, pas de pipeline, pas d'environnement de staging, pas de
  journal de déploiement (voir `docs/audit-devops.md`).
- Les valeurs v0 sont donc **estimées** à partir du **témoignage du développeur** de l'application (PFE), recueilli le
  08/12/2026 :
  - durée du développement : environ **4 mois** ;
  - mises en service : **4** démonstrations (encadrant, soutenance), l'application étant lancée **à la main sur le
    PC du développeur** (API depuis l'IDE / Maven, client avec `ng serve`, MongoDB local) ;
  - **1** démonstration a échoué et a demandé une réparation, faite en **moins d'1 heure** ;
  - une modification du code était visible **en local en quelques minutes** (relance de l'application).

Ici, « mise en production » = mise en service de l'application pour une démonstration (il n'y a jamais eu de
serveur de production).

## 2. Résultats v0

| Indicateur DORA | Valeur v0 (estimée) | Calcul | Niveau DORA 2024 |
|---|---|---|---|
| Fréquence de déploiement | **≈ 1 par mois** | 4 mises en service / ≈ 4 mois | **faible** (limite moyen / faible : « une fois par mois ») |
| Délai de mise en production (*lead time for changes*) | **médiane ≈ 2 semaines** (de quelques jours à ≈ 1 mois) | une modification n'arrive en « production » qu'à la démonstration suivante ; intervalle entre 2 démonstrations ≈ 1 mois ; une modification faite à un moment quelconque de cet intervalle attend entre 0 et ≈ 1 mois, donc la **médiane** est ≈ la moitié | **moyen** (entre 1 semaine et 1 mois) |
| Taux d'échec des changements | **25 %** | 1 démonstration en échec / 4 | entre **élevé** (20 %) et **faible** (40 %) |
| Temps de rétablissement (*MTTR*) | **< 1 heure** | 1 seul incident, réparé en moins d'1 heure | **élite** (< 1 heure) |

Remarques :
- Le sujet demande la **médiane** du délai de mise en production : c'est la valeur retenue. Sans trace de chaque
  modification, elle est estimée par le raisonnement ci-dessus (attente répartie de façon régulière sur l'intervalle).
- « quelques minutes » est le délai pour voir une modification **en local**, pas pour la livrer : il n'est pas retenu
  comme délai de mise en production.

**Grille utilisée (rapport DORA 2024, groupes de performance)** :

| Groupe | Délai de mise en production | Fréquence de déploiement | Taux d'échec | Rétablissement |
|---|---|---|---|---|
| Élite | < 1 jour | à la demande (plusieurs fois par jour) | 5 % | < 1 heure |
| Élevé | 1 jour à 1 semaine | 1 fois par jour à 1 fois par semaine | 20 % | < 1 jour |
| Moyen | 1 semaine à 1 mois | 1 fois par semaine à 1 fois par mois | 10 % | < 1 jour |
| Faible | 1 à 6 mois | 1 fois par mois à 1 fois tous les 6 mois | 40 % | 1 semaine à 1 mois |

Source : Google Cloud, *Accelerate State of DevOps Report 2024*, repris dans
<https://octopus.com/blog/2024-devops-performance-clusters> (source secondaire : le rapport original n'a pas pu être
consulté directement). Dans le rapport 2024, le groupe « moyen » a un taux d'échec plus bas que le groupe « élevé » ;
la grille est reprise telle quelle.

## 3. Interprétation

- Le processus de livraison de v0 est **manuel et rare** : une livraison par mois environ, sur un seul poste, sans
  étape automatique (build, tests, analyse, déploiement).
- Un déploiement sur quatre a échoué : sans tests ni pipeline, les erreurs sont découvertes **pendant** la
  démonstration.
- Le rétablissement est rapide (< 1 h, niveau élite sur le papier), mais parce que l'application tourne sur le PC du développeur, qui corrige
  lui-même ; ce n'est pas reproductible par une autre personne ni sur un autre poste.
- Ces constats vont dans le sens des hypothèses notées par l'équipe avant la mesure : absence de pipeline et de
  staging (H7), contexte PFE « démontrer une fois » (H14). Elles sont tranchées en phase Analyze.

## 4. Limites

1. **Estimations déclaratives** : une seule source (le développeur), de mémoire, sans trace écrite (pas d'historique
   Git d'origine, pas de journal de déploiement). Marge d'erreur importante.
2. **Petit échantillon** : 4 déploiements et 1 incident ; le taux d'échec (25 %) et le MTTR ne sont pas
   statistiquement fiables.
3. **Définition adaptée** : « production » = démonstration sur le poste du développeur, pas un serveur exploité par
   des utilisateurs.
4. Les valeurs v1 seront calculées **à partir de traces** (historique Git, exécutions GitHub Actions, déploiements
   staging par `scripts/deploy.sh`) : la comparaison v0 / v1 doit rappeler cette différence de méthode.

## 5. Comment mesurer en v1 (même définition)

| Indicateur | Source v1 |
|---|---|
| Fréquence de déploiement | nombre de déploiements staging réussis (job de déploiement GitHub Actions) / période |
| Délai de mise en production | **médiane** du temps entre le premier commit d'une PR et son déploiement staging |
| Taux d'échec des changements | déploiements suivis d'un correctif ou d'un retour arrière / déploiements |
| Temps de rétablissement | temps entre un déploiement en échec (ou pipeline rouge sur `develop`) et le déploiement corrigé suivant |
