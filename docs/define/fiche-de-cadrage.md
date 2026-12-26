# Fiche de cadrage — DomiAffaire

ISAMM · 3INLOG · 2026-2027 · DevOps & IaC (Dr. Kachroudi) et Qualité du Logiciel (Dr. Ben Abdallah)

| Rubrique | Contenu |
|---|---|
| **Application** | DomiAffaire, plateforme web de domiciliation d'entreprises : demandes de domiciliation, demandes de consultation avec un comptable, packs, échéances, documents, blog, FAQ. Rôles : visiteur, client, comptable, admin. |
| **Origine** | Projet de fin d'études. |
| **Auteur initial** | Wassim Ouertani. |
| **Stack** | API : Spring Boot 3.1.10, Java 17, Maven, MongoDB, JWT. Client web : Angular 15.2, TypeScript 4.9. |
| **Taille** | API : 131 fichiers Java, 129 classes, interfaces et énumérations, environ 6 400 lignes. Client : 149 fichiers TypeScript (70 composants, 8 services, 4 guards), environ 9 000 lignes. |
| **Périmètre** | API + client web + MongoDB (hors application mobile, microservice de chat et notebook ML). |
| **Référence** | Tag `v0-baseline` (commit `84216f3`). |

## État DevOps initial

- **Gestion de versions :** un seul commit d'import, pas de PR ni de revue.
- **Tests :** aucun.
- **Conteneurisation :** aucune.
- **CI/CD :** aucune.
- **Documentation :** seulement le README par défaut d'Angular.

## Caractéristiques ISO/IEC 25010:2023 retenues

| Caractéristique | Pourquoi |
|---|---|
| Maintenabilité | Code écrit seul, sans revue ni test. Une classe de service de 1 585 lignes (1 397 non vides), et 104 blocs `try` recopiés dans les contrôleurs. Les testeurs du questionnaire signalent des défauts à corriger sans régression. |
| Sécurité | Données personnelles et documents d'entreprise, 4 rôles. Des routes publiques renvoient les comptes avec le hash du mot de passe, 13 routes de modification n'ont pas de contrôle d'autorisation, un code d'inscription est écrit en dur. Confiance des testeurs : 2,5 / 4. |

Le détail des sous-caractéristiques, des métriques et des seuils est dans `docs/contrat-qualite.md`.

## Équipe

| Nom | Prénom |
|---|---|
| Ouertani | Wassim |
| Cherif | Ines |
| Chabouh | Firas |
| Gharbi | Rihab |

**Chef de projet :** Wassim Ouertani.

## Validation

| Enseignant | Date | Signature |
|---|---|---|
| Dr. Kachroudi | | |
| Dr. Ben Abdallah | | |
