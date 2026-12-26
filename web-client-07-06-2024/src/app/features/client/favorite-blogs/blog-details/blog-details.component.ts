import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { Subscription } from 'rxjs';
import { MESSAGE_CHARGEMENT_IMPOSSIBLE } from 'src/app/core/erreurs/gestionnaire-erreurs-global';
import { ClientService } from 'src/app/core/services/client.service';
import { ToastService } from 'src/app/core/services/toast.service';
import { DateApi, dateDeLApi } from 'src/app/core/utils/date-api';
import { EtatChargement } from 'src/app/shared/components/etat-chargement/etat-chargement.component';

@Component({
  selector: 'app-blog-details',
  templateUrl: './blog-details.component.html',
  styleUrls: ['./blog-details.component.css']
})
export class BlogDetailsComponent implements OnInit {
  blog: any;
  etat: EtatChargement = 'chargement';
  private chargement?: Subscription;

  constructor(
    private route: ActivatedRoute,
    private clientService: ClientService,
    private toastService: ToastService
  ) {}

  ngOnInit(): void {
    // Get the blog id from the route parameters
    this.route.paramMap.subscribe((params) => {
      const blogId = params.get('id');
      // Nouvel identifiant dans l'URL : l'ancien blog n'est plus affiché et sa réponse, si elle arrive, est ignorée
      this.blog = undefined;
      this.etat = 'chargement';
      this.chargement?.unsubscribe();
      if (blogId) {
        // Call the service method to fetch the blog details
        this.chargement = this.clientService.getBlogByID(blogId).subscribe({
          next: (data) => {
            const blog = data as { createdAt: DateApi };
            this.blog = { ...blog, createdAt: dateDeLApi(blog.createdAt) }; // tableau de l'API : refusé par DatePipe
            this.etat = 'pret';
          },
          error: (err: HttpErrorResponse) => {
            // 404 : le blog n'existe pas, ce n'est pas une panne (message dans la page, sans toast)
            if (err.status === 404) {
              this.etat = 'vide';
              return;
            }
            this.etat = 'erreur';
            this.toastService.showToast('error', MESSAGE_CHARGEMENT_IMPOSSIBLE);
          },
        });
      }
    });
  }
  

 


 
}