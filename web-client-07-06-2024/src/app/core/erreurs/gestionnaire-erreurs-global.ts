import { HttpErrorResponse } from '@angular/common/http';
import { ErrorHandler, Injectable, NgZone } from '@angular/core';
import { ToastService } from '../services/toast.service';

export const MESSAGE_CHARGEMENT_IMPOSSIBLE = 'Unable to load data. Please try again later.';

// Gestionnaire d'erreurs global (action 5). Une erreur HTTP qu'aucun composant ne traite (subscribe sans branche
// « error ») est transmise par RxJS puis par la zone d'Angular jusqu'ici : l'utilisateur voit un message au lieu
// d'une page muette. Les composants n'ont donc pas besoin d'une branche « error » qui recopie ce message.
// Source : https://v15.angular.io/api/core/ErrorHandler
@Injectable()
export class GestionnaireErreursGlobal extends ErrorHandler {
  constructor(private readonly toastService: ToastService, private readonly zone: NgZone) {
    super();
  }

  override handleError(erreur: unknown): void {
    super.handleError(erreur); // trace habituelle d'Angular, inchangée
    if (erreur instanceof HttpErrorResponse) {
      // Angular appelle ce gestionnaire hors de sa zone : NgZone.run fait afficher le toast
      this.zone.run(() => this.toastService.showToast('error', MESSAGE_CHARGEMENT_IMPOSSIBLE));
    }
  }
}
