Lighthouse 13.7.0, preset desktop, 1 passage par page, Chrome 158 headless, client v0 servi par ng serve (Node 18.20.8).
Condition identique pour les 5 pages : bundles en cache (prechauffage sur /login), pages publiques avant connexion, pages /client apres connexion du compte de test.

| Page | Perf | Access. | Bonnes pratiques | SEO | FCP | LCP | TBT | CLS | Poids |
|---|---|---|---|---|---|---|---|---|---|
| accueil | 28 | 90 | 96 | 82 | 1.6 s | 2.3 s | 670 ms | 0.495 | 1.7 Mo |
| inscription | 69 | 92 | 100 | 91 | 1.0 s | 1.0 s | 570 ms | 0.012 | 0.7 Mo |
| domiciliation | 72 | 88 | 73 | 73 | 0.9 s | 0.9 s | 480 ms | 0 | 1.8 Mo |
| blog | 62 | 87 | 73 | 82 | 1.0 s | 2.6 s | 370 ms | 0 | 0.4 Mo |
| espace-client | 62 | 83 | 73 | 82 | 0.9 s | 2.5 s | 440 ms | 0 | 0.7 Mo |
