# Défaut v0 : bouton sans effet dans la liste des consultations

Auteure : Rihab Gharbi. Version testée : tag `v0-baseline` (commit `84216f3`). Test du 08/12/2026, de 00:33 à 00:47.

**Statut : confirmé.** Rien n'a été corrigé.

## 1. Environnement

| Élément | Valeur |
|---|---|
| Base | `mongo:6.0` dans Docker (version 6.0.28), port 27017 |
| API | `cd ../v0/api && ./mvnw spring-boot:run`, port 8080 (« Started ApiApplication in 4.548 seconds ») |
| Client | `cd ../v0/web-client-07-06-2024 && npm ci --legacy-peer-deps && npx ng serve`, port 4200, Node 18.20.8 |
| Variables | `JWT_SECRET` (généré avec `openssl rand -base64 32`), `LINK`, `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` (valeurs factices), jamais écrites dans un fichier |
| Navigateur | Chrome, outils de développement (F12, onglet Console) |

`npm ci` seul échoue (`ERESOLVE`) : `@tinymce/tinymce-angular@8.0.0` demande `@angular/common >= 16.0.0`, alors que le projet utilise `@angular/common 15.2.10`. L'option `--legacy-peer-deps` installe les dépendances sans modifier `package.json` ni `package-lock.json`.

## 2. Étapes pour reproduire

1. Créer un compte **client** de test, se connecter, ouvrir `/client/consultation-request` et envoyer une demande avec des données fictives (sujet « Test consultation v0 », date future, budget 100). La demande apparaît dans la liste du client avec le statut `IN_PROGRESS`.
2. Créer un compte **comptable** de test (rôle Accountant, code `abcd`) et se connecter.
3. Ouvrir `/accountant/in-progress-consultations` (« Consultation Requests », onglet Inbox). La demande du client apparaît.
4. Ouvrir la console (F12), la vider, puis cliquer sur chaque commande de la liste, une par une.

## 3. Résultat obtenu

| Commande | Résultat | Console |
|---|---|---|
| Details | La fenêtre « Consultation Request Details » s'ouvre → **fonctionne** | aucune nouvelle erreur |
| ✓ (accepter) | La fenêtre « Are you sure you want to accept this consultation request? » s'ouvre → **fonctionne** (non confirmé) | rien de lié au bouton |
| ✖ (refuser) | La fenêtre « Are you sure you want to reject this consultation request? » s'ouvre → **fonctionne** (non confirmé) | rien de lié au bouton |
| **Print** | Le bouton prend le focus, **rien ne se passe** : pas de fenêtre d'impression, la page ne change pas | aucun message |
| **Filters ▾** | **Le menu ne s'ouvre pas**, la liste ne change pas | `Uncaught (in promise) TypeError: Cannot read properties of undefined (reading 'dispatchEvent')` dans `dropdown.js` et `app.js` |
| **Search mail** | Le texte s'écrit (« zzz »), **la liste ne change pas** | aucune erreur propre à la recherche |

**Résultat attendu par l'utilisateur :** Print lance une impression, Filters ouvre un menu et filtre la liste, Search filtre les demandes.

Erreur présente à chaque chargement de page, sans lien avec ces boutons : `ERROR TypeError: Cannot read properties of undefined (reading 'image')` à `navbar.component.html:196:17`.

## 4. Cause dans le code v0 (lecture seule)

Fichiers : `web-client-07-06-2024/src/app/features/accountant/consultation-validation/in-progress-consultations/in-progress-consultations.component.html` et `.ts`, lus avec `git show v0-baseline:…`.

- **Print** (html, lignes 52-54) : `<button class="btn btn-primary shadow-md mr-2">Print</button>`. Le bouton n'a **aucun `(click)`**.
- **Search mail** (html, lignes 45-49) : `<input type="text" … placeholder="Search mail" />`. Le champ n'a **aucune liaison** (`ngModel`, `(input)` ou `(keyup)`).
- **Filters** (html, lignes 66-76) : le menu utilise la classe `dropdown` du thème, gérée par `./assets/dist/js/vendors/dropdown.js` et `./assets/dist/js/app.js` (chargés dans `src/index.html`, lignes 33 et 47), pas par Angular. Ce script lève l'erreur `dispatchEvent`. Les choix (All, None, Accepted, Rejected, Validated) sont des liens `<a href="">` sans action.
- Le fichier `.ts` ne contient que : `getInProgressConsultationRequests`, `openDetailsModal` / `closeDetailsModal`, `accept` / `reject`, `openAcceptModal` / `closeAcceptModal`, `openRejectModal` / `closeRejectModal`, `confirmAccept` / `confirmReject`. Aucune méthode d'impression, de recherche ou de filtre : seuls les boutons qui ont une méthode fonctionnent.

Les 3 autres pages de la liste (`accepted-requests`, `rejected-requests`, `validated-consultations`) contiennent le même code : 1 bouton Print, 1 champ Search mail, 5 liens `href=""`, aucune méthode print/search/filter dans le `.ts` (comptage `grep` dans v0, non testé dans l'interface).

## 5. Lien avec la qualité

- Le défaut touche l'**aptitude fonctionnelle** : trois commandes affichées ne font rien. Le comptable croit pouvoir imprimer, filtrer ou chercher, sans aucun message d'erreur.
- Il est relié à M2 : le même gabarit HTML est copié dans les 4 pages de la liste (`accepted-requests.component.html` et `validated-consultations.component.html` sont dans les fichiers les plus dupliqués du client). Le même défaut existe donc dans les 4 pages.

## 6. Preuves

Dans `captures-consultations/` :

| Capture | Ce qu'elle montre |
|---|---|
| `47-comptable-liste-consultations.png` | La liste du comptable avec la demande de test |
| `49-comptable-details.png` | Details : la fenêtre s'ouvre (fonctionne) |
| `50-comptable-print.png` | Print : rien ne se passe, console vide |
| `51-comptable-filters.png` | Filters : le menu ne s'ouvre pas, erreurs `dispatchEvent` |
| `52-comptable-search.png` | Search : « zzz » saisi, la liste ne change pas |

Les autres captures du test (formulaire du client, inscription du comptable, fenêtres ✓ et ✖) sont conservées par l'auteure.
