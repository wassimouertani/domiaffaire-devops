import { NgIf } from '@angular/common';
import { Component, Input } from '@angular/core';
import { MESSAGE_CHARGEMENT_IMPOSSIBLE } from 'src/app/core/erreurs/gestionnaire-erreurs-global';

/** État d'une requête de chargement. */
export type EtatRequete = 'chargement' | 'erreur' | 'pret';
/** État affiché par une page : celui de la requête, ou « vide » quand la liste chargée est vide. */
export type EtatChargement = EtatRequete | 'vide';

/** L'état « vide » dépend de la liste actuelle : retirer le dernier élément affiche le message de liste vide. */
export function etatListe(requete: EtatRequete, liste: readonly unknown[]): EtatChargement {
  return requete === 'pret' && liste.length === 0 ? 'vide' : requete;
}

// Chargement, liste vide et erreur des pages du blog (action 5, cas 1 et 2 de docs/mesures/v0/defauts/blog.md :
// page blanche). Un seul composant pour ne pas recopier ces messages dans chaque page. role="status" et
// role="alert" font lire le message par les lecteurs d'écran.
// Sources : https://v15.angular.io/guide/standalone-components
// et https://developer.mozilla.org/en-US/docs/Web/Accessibility/ARIA/Roles/status_role
@Component({
  selector: 'app-etat-chargement',
  standalone: true,
  imports: [NgIf],
  templateUrl: './etat-chargement.component.html',
  styles: [':host { display: block; }'],
})
export class EtatChargementComponent {
  @Input() etat: EtatChargement = 'chargement';
  @Input() messageVide = '';
  readonly messageErreur = MESSAGE_CHARGEMENT_IMPOSSIBLE;
}
