# Mesure v1 de Firas : M3, M4, build de production, famille web

Commit mesuré : `26b4405` (26b4405dbf4372d689c5577ee399433afb091511) ; mesure officielle, partie de Firas avant le tag v1-final.

Parties trouvées : build (`26b4405`), eslint (`26b4405`), sonar (`26b4405`), web (`26b4405`).

## M3, M4 et build de production

| Mesure | v0 | v1 | Seuil | Atteint ? |
|---|---|---|---|---|
| M3 `System.out` / `System.err` dans l'API (S106) | 5 | 0 | 0 | oui |
| M3 `printStackTrace` dans l'API (S4507, à la place de S1148) | 2 | 0 | 0 | oui |
| M3 Appels `console.*` dans le client (ESLint `no-console`) | 152 (142 `console.log` + 10 `console.error`, `eslint-v0-resume.txt`) | 0 | 0 | oui |
| M3 Méthodes de complexité cognitive > 15 (S3776), API | 1 | 0 | 0 | oui |
| M3 Méthodes de complexité cognitive > 15 (S3776), client | 1 | 0 | 0 | oui |
| M3 Méthodes de complexité cyclomatique > 20 (S1541), API | 0 | 0 | 0 | oui |
| M3 Méthodes de complexité cyclomatique > 20 (S1541), client | 0 | 0 | 0 | oui |
| M4 Ratio de dette technique, API | 2,9 % (A, 5581 lignes) | 0,3 % (A, 5097 lignes) | < 5 % (note A) | oui |
| M4 Ratio de dette technique, client | 0,2 % (A, 37013 lignes) | 0,1 % (A, 36725 lignes) | < 5 % (note A) | oui |
| M4 `any` dans le code nouveau ou modifié depuis v0 (ESLint `no-explicit-any`) | - (pas de nouveau code à v0) | 6 sur 527 lignes de 68 fichiers : `src/app/features/accountant/consultation-validation/outils/filtre-consultations.pipe.ts:7:20`, `src/app/features/accountant/consultation-validation/outils/filtre-consultations.pipe.ts:7:94`, `src/app/features/accountant/consultation-validation/outils/filtre-consultations.ts:7:32`, `src/app/features/accountant/consultation-validation/outils/filtre-consultations.ts:15:35`, `src/app/features/accountant/consultation-validation/outils/filtre-consultations.ts:31:45`, `src/app/features/accountant/consultation-validation/outils/filtre-consultations.ts:32:67` | 0 | **non** |
| M4 `any` dans tout le client, ESLint (information) | 405 | 392 | - | - |
| M4 `any` dans tout le client, `grep` du contrat (information) | 405 | 392 | - | - |
| Commentaires `eslint-disable` dans le client (information, comptés car ESLint n'a pas `--no-inline-config`, comme v0) | - | 0 | - | - |
| Build de production Angular | échec, 3 budgets de style dépassés | réussi ; total initial 581.83 kB | build réussi (cible de l'action 8) | oui |

## Famille web (pas de seuil dans le contrat : comparaison seulement)

| Page | Performance v0 → v1 | Accessibilité | Bonnes pratiques | SEO | CLS | TBT (ms) | Règles axe violées (critiques) | `<h1>` / `<main>` |
|---|---|---|---|---|---|---|---|---|
| accueil | 28 → 73 | 90 → 90 | 96 → 96 | 82 → 82 | 0,495 → 0,238 | 671 → 180 | 5 (1) → 5 (1) | non / non → non / non |
| inscription | 69 → 82 | 92 → 92 | 100 → 100 | 91 → 91 | 0,012 → 0,012 | 565 → 277 | 4 (1) → 4 (1) | non / non → non / non |
| domiciliation | 72 → 77 | 88 → 88 | 73 → 77 | 73 → 73 | 0,000 → 0,000 | 485 → 120 | 5 (1) → 5 (1) | non / non → non / non |
| blog | 62 → 66 | 87 → 88 | 73 → 77 | 82 → 82 | 0,000 → 0,000 | 369 → 463 | 6 (1) → 6 (1) | non / non → non / non |
| espace-client | 62 → 82 | 83 → 83 | 73 → 77 | 82 → 82 | 0,000 → 0,000 | 443 → 250 | 9 (2) → 9 (2) | non / non → non / non |

Versions : Lighthouse 13.7.0 / Chrome 158 (v0) → Lighthouse 13.7.0 / Chrome 159 (v1) ; axe-core 4.14.1 → 4.14.1.

1 passage Lighthouse par page, comme v0 : les scores peuvent varier de quelques points d'un passage à l'autre.
