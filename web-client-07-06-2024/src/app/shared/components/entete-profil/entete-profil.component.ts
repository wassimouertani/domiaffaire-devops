import { NgIf } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Champs du profil affichés dans l'en-tête (réponse de api/clients/<email> ou api/accountants/<email>). */
export interface ProfilEntete {
  firstName?: string;
  lastName?: string;
  role?: string;
  image?: string;
}

// En-tête des pages update-profile et change-password, côté client et côté comptable : il était recopié dans
// les 4 gabarits (duplication du nouveau code à 10,26 % sur la PR 68, action 5). Composant autonome, importé par
// les deux modules de profil. Le profil peut être absent tant que la requête n'a pas répondu.
// Sources : https://v15.angular.io/guide/standalone-components et https://v15.angular.io/guide/inputs-outputs
@Component({
  selector: 'app-entete-profil',
  standalone: true,
  imports: [NgIf, RouterLink],
  templateUrl: './entete-profil.component.html',
  styles: [':host { display: block; }'],
})
export class EnteteProfilComponent {
  @Input() profil?: ProfilEntete;
  @Input() espace: 'client' | 'accountant' = 'client';
  @Input() pageCourante: 'update-profile' | 'change-password' = 'update-profile';
  @Output() deconnexion = new EventEmitter<void>();

  /** Second lien : vers l'autre page du profil (mêmes textes qu'avant). */
  get autreLien(): { page: string; texte: string } {
    return this.pageCourante === 'update-profile'
      ? { page: 'change-password', texte: 'Change password' }
      : { page: 'update-profile', texte: 'Update Profile' };
  }
}
