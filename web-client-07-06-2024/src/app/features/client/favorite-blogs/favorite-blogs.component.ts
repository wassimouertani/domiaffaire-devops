import { Component, OnInit } from '@angular/core';
import { MESSAGE_CHARGEMENT_IMPOSSIBLE } from 'src/app/core/erreurs/gestionnaire-erreurs-global';
import {
  EtatChargement,
  EtatRequete,
  etatListe,
} from 'src/app/shared/components/etat-chargement/etat-chargement.component';
import { BlogsEnregistres } from './blogs-enregistres';

@Component({
  selector: 'app-favorite-blogs',
  templateUrl: './favorite-blogs.component.html',
  styleUrls: ['./favorite-blogs.component.css']
})
export class FavoriteBlogsComponent extends BlogsEnregistres implements OnInit {
  savedBlogs: any[] = [];
  requete: EtatRequete = 'chargement';
  get etat(): EtatChargement {
    return etatListe(this.requete, this.savedBlogs);
  }
  ngOnInit(): void {
    this.getSavedBlogs();
  }

  getSavedBlogs() {
    this.clientService.getSavedBlogs().subscribe({
      next: (data: any) => {
        this.savedBlogs = data;
        this.requete = 'pret';
      },
      error: () => {
        this.requete = 'erreur';
        this.toastService.showToast('error', MESSAGE_CHARGEMENT_IMPOSSIBLE);
      },
    });
  }
}
