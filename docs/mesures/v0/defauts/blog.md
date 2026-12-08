# Défaut v0 : « page blanche / chargement sans fin du blog »

**Responsable :** Firas · **Version :** tag `v0-baseline` (commit `84216f3`) · **Date :** 2026-12-08
**Verdict : confirmé en partie.** La **page blanche** est reproduite. Le **chargement sans fin** n'est pas reproduit :
aucune requête ne reste en attente.

## Environnement
- v0 locale : API Spring Boot (JDK 17) sur `:8080`, MongoDB `mongo:6.0`, client Angular servi par `ng serve` (Node 18.20.8) sur `:4200`.
- Base `domi_db` neuve : aucun blog, aucun compte admin. La création de l'admin est en commentaire dans `ApiApplication.java`,
  donc personne ne peut publier de blog.
- Compte client de test, créé par la page d'inscription (rôle `CLIENT`). Ni son adresse ni son mot de passe ne sont écrits ici.
- Observation automatisée : Chrome 158 headless piloté par puppeteer-core 26.0.0, avec le script `outils/lighthouse-mesure/observe-page.mjs`.
  Le script se connecte comme le client v0 (`POST /api/auth/login`, puis `token` et `userRole` dans `sessionStorage`),
  ouvre la page, attend **20 s**, puis relève les appels API, les requêtes encore en attente, les erreurs console et une capture.

```bash
cd outils/lighthouse-mesure
export CHROME_PATH=".../chrome.exe" LH_EMAIL="<compte de test>" LH_PASSWORD="<mot de passe>"
MSYS_NO_PATHCONV=1 node observe-page.mjs /client/all-blogs        ../../docs/mesures/v0/web/captures/14-blog-liste-v0.png
MSYS_NO_PATHCONV=1 node observe-page.mjs /client/blog/inexistant  ../../docs/mesures/v0/web/captures/15-blog-detail-inexistant-v0.png
```

## Étapes et résultats obtenus

### Cas 1 : liste des blogs `/client/all-blogs` (base sans blog)
1. Se connecter comme client.
2. Cliquer sur **Blogs** dans la barre de navigation, ce qui ouvre `/client/all-blogs`.

**Résultat :** sous la barre de navigation, seuls le titre « Blogs » et le bouton « Visit saved blogs » s'affichent.
**Le reste de la page est vide** : aucun article, aucun message « aucun blog », aucun indicateur de chargement.
Capture : `web/captures/14-blog-liste-v0.png`.

| Relevé (après 20 s) | Valeur |
|---|---|
| `GET /api/clients/blogs` | **200** |
| `GET /api/clients/saved-blogs` | 200 |
| Requêtes encore en attente | **aucune** |
| Erreurs console | 9, dont `TypeError: Cannot read properties of undefined (reading 'image')`, `jQuery is not defined`, `$ is not a function`, `Cannot read properties of undefined (reading 'fn')` |
| Police Google Fonts | bloquée (`ERR_BLOCKED_BY_ORB`) : l'URL contient des attributs `_ngcontent-…` injectés par Angular dans un `@import` de CSS de composant |

### Cas 2 : détail d'un blog inexistant `/client/blog/inexistant`
**Résultat :** **page entièrement blanche** sous la barre de navigation. L'API répond **404**, et le client ne fait
qu'un `console.log` : l'utilisateur ne voit aucun message. Capture : `web/captures/15-blog-detail-inexistant-v0.png`.

| Relevé (après 20 s) | Valeur |
|---|---|
| `GET /api/clients/blogs/inexistant` | **404** |
| Requêtes encore en attente | aucune |
| Erreurs console | 11, dont `ERROR [object HttpErrorResponse]` et la même `TypeError … 'image'` |

## Cause (lecture du code v0, sans modification)
- `features/client/favorite-blogs/all-blogs/all-blogs.component.html` : la liste est un simple `*ngFor="let item of blogs"`.
  Il n'y a **ni état « liste vide », ni indicateur de chargement**. Avec 0 blog, la zone reste blanche.
- `all-blogs.component.ts` : dans les `subscribe`, la branche `error` fait seulement `console.log(err)`. Une erreur d'API
  (404, 500, API arrêtée) donne donc **la même page blanche**, sans message.
- L'erreur `reading 'image'` vient de `NavbarComponent` (template `li_45`), qui lit l'image d'un objet pas encore chargé.
  Elle apparaît sur **toutes** les pages client, pas seulement sur le blog.

## Lien avec Lighthouse (`web/lighthouse/lh-blog.report.json`)
- Performance **62**, LCP **2,6 s**, TBT 370 ms : la page **finit** bien de charger, ce qui confirme l'absence de chargement sans fin.
- Bonnes pratiques **73** : l'audit `errors-in-console` échoue, avec les mêmes erreurs `TypeError … 'image'`.
- Poids : 0,4 Mo. Ce n'est pas le poids qui explique la page blanche, c'est l'absence d'état vide ou d'erreur affiché à l'utilisateur.

## Limite
- Sans compte admin, la base ne contient **aucun blog**. Le comportement avec des articles réels (affichage des images
  `item.createdBy…`) n'a pas été observé. Le « chargement sans fin » signalé dans l'audit pourrait n'apparaître qu'avec
  des données. À revérifier en v1 avec un blog inséré, en écrivant cette insertion dans le rapport.
- Aucune ligne de code n'a été modifiée. Seules des données de test (2 comptes client) ont été créées par l'interface d'inscription.
