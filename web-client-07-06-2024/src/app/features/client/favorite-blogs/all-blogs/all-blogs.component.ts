import { Component, OnInit } from '@angular/core';
import { forkJoin } from 'rxjs';
import { MESSAGE_CHARGEMENT_IMPOSSIBLE } from 'src/app/core/erreurs/gestionnaire-erreurs-global';
import { DateApi, dateDeLApi } from 'src/app/core/utils/date-api';
import {
  EtatChargement,
  EtatRequete,
  etatListe,
} from 'src/app/shared/components/etat-chargement/etat-chargement.component';
import { BlogsEnregistres } from '../blogs-enregistres';

@Component({
  selector: 'app-all-blogs',
  templateUrl: './all-blogs.component.html',
  styleUrls: ['./all-blogs.component.css'],
})
export class AllBlogsComponent extends BlogsEnregistres implements OnInit {
  blogs: any[] = [];
  savedBlogs: any[] = [];
  requete: EtatRequete = 'chargement';
  get etat(): EtatChargement {
    return etatListe(this.requete, this.blogs);
  }
  ngOnInit(): void {
    this.chargerBlogs();
  }
  // Les deux listes sont chargées ensemble (forkJoin) : une seule branche « error », donc un seul toast,
  // même si les deux requêtes échouent. Source : https://rxjs.dev/api/index/function/forkJoin
  chargerBlogs() {
    forkJoin([this.clientService.getAllBlogs(), this.clientService.getSavedBlogs()]).subscribe({
      next: ([blogs, enregistres]) => {
        this.blogs = (blogs as { createdAt: DateApi }[]).map((item) => ({
          ...item,
          createdAt: dateDeLApi(item.createdAt),
        }));
        this.savedBlogs = enregistres as unknown[];
        this.requete = 'pret';
      },
      error: () => {
        this.requete = 'erreur';
        this.toastService.showToast('error', MESSAGE_CHARGEMENT_IMPOSSIBLE);
      },
    });
  }
}
