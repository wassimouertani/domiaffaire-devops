# Défaut : erreur à l'envoi de la demande de domiciliation — reproduction v0

Responsable : Wassim Ouertani. Version testée : tag `v0-baseline` (commit `84216f3`), sans aucune modification du code.
Date : 08/12/2026.

**Résultat : défaut CONFIRMÉ**, avec deux causes distinctes (cas 4 et 5). Rien n'a été corrigé (correction en Improve).

## 1. Environnement

| Élément | Valeur |
|---|---|
| API | `mvnw.cmd spring-boot:run` (worktree `v0/api`), port 8080, MongoDB `mongo:6.0` (Docker) |
| Client | `npm ci --legacy-peer-deps` puis `npx ng serve` (worktree `v0/web-client-07-06-2024`), port 4200 |
| Navigateur | Google Chrome, outils de développement (onglet Network, « Keep log ») |
| Compte | client de test `client.defaut@mesure.test` (rôle CLIENT), créé pour la mesure |
| Page | `http://localhost:4200/client/domiciliation-request` |

## 2. Cas testés

Pour chaque cas : remplir le formulaire, cliquer sur **Submit**, relever le message à l'écran et la requête dans Network.
Fichiers joints : un petit PDF (< 1 Mo) dans chaque champ fichier, sauf au cas 5.

| # | Parcours (Legal form / Company status) | Données particulières | Requête | Réponse | Message à l'écran | Résultat |
|---|---|---|---|---|---|---|
| 1 | Natural person | CIN `12345678` | `POST /api/clients/domiciliations/domiciliation-request/pp` | **200** | « Domiciliation Request Sent Successfully » | OK |
| 2 | Corporation / In Process | CIN `12345678`, SARL, capital 1000 | `POST …/domiciliation-request/pm/in-process` | **200** | « Domiciliation Request Sent Successfully » | OK |
| 3 | Corporation / Transfer | CIN `12345678`, petits fichiers | `POST …/domiciliation-request/pm/transfer` | **200** | « Domiciliation Request Sent Successfully » | OK |
| 4 | Natural person, puis Corporation / Transfer | CIN commençant par 0 (`01234567`, `02345678`) | `POST …/pp` | **400** | « An error occurred: Invalid CIN » | **défaut** |
| 5 | Natural person | fichier joint trop gros (> 10 Mo) | `POST …/pp` (et `…/pm/transfer` : requête de 33 107 692 octets) | **aucune** : `(failed) net::…` après 2,17 s, 0 octet reçu | « An error occurred: true » | **défaut** |

## 3. Analyse (lecture du code v0, sans modification)

### Cause 1 : règle du CIN différente entre le client et l'API (cas 4)
- Le formulaire accepte **tout** CIN de 8 chiffres : `domiciliation-request.component.ts`, `Validators.pattern(/^[0-9]*$/)` +
  longueur 8.
- L'API refuse un CIN qui commence par 0 : `api/.../dto/DomiciliationPostRequest.java`, ligne 8,
  `@Pattern(regexp = "^[1-2-3-4-5-6-7-8|9]\\d{7}$", message = "Invalid CIN")`.
- Conséquence : le formulaire semble valide, l'envoi échoue. Le message « Invalid CIN » arrive seulement après l'envoi
  des fichiers.

### Cause 2 : fichier trop gros, sans contrôle ni message clair (cas 5)
- L'API limite la taille : `application.properties`, `spring.servlet.multipart.max-file-size=10MB` et
  `max-request-size=10MB`.
- Le client ne vérifie **pas** la taille des fichiers avant l'envoi et n'affiche pas la limite.
- Au-delà de 10 Mo, la connexion est coupée sans réponse HTTP (statut `(failed)` dans Network).
- Le message affiché, « An error occurred: true », ne dit rien à l'utilisateur. Le code d'erreur du composant parcourt
  les propriétés de `err.error` ; pour une erreur réseau, c'est un événement du navigateur dont la seule propriété
  propre est `isTrusted: true`, d'où le texte « true ».

## 4. Conclusion

| Question | Réponse |
|---|---|
| Défaut confirmé à v0 ? | **Oui** |
| Parcours touchés | les 3 (personne physique, personne morale en création, transfert) : la cause est commune |
| Causes | 1) règle du CIN incohérente entre client et API ; 2) limite de 10 Mo non contrôlée par le client + message d'erreur incompréhensible |
| Envoi normal (CIN valide, fichiers < 10 Mo) | fonctionne sur les 3 parcours (HTTP 200) |
| Correction | prévue en Improve (aucune modification à v0) |

**Limites :**
- Tests manuels, faits une fois, par une personne, sur un poste local ; pas encore de test automatisé.
- La trace de l'API pour le cas 5 (exception attendue : dépassement de la taille maximale) n'a pas été relevée.
- Les comptes et demandes de test sont dans la base MongoDB locale de mesure uniquement.

## 5. Preuves

Captures d'écran dans ce dossier (sans jeton ni cookie visibles) :
- `cas1-pp-200.png` : envoi personne physique réussi ;
- `cas2-pm-in-process-200.png` : envoi personne morale en création réussi ;
- `cas3-pm-transfer-200.png` : envoi transfert réussi ;
- `cas4-cin-invalide-400.png` : « An error occurred: Invalid CIN » + 400 ;
- `cas5-fichier-trop-gros-failed.png` : « An error occurred: true » + `(failed)`.
