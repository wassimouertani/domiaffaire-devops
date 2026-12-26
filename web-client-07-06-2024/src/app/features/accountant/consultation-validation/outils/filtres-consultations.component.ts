import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FILTRES_CONSULTATION, FiltreConsultation } from './filtre-consultations';

/**
 * Menu « Filters » des 4 listes de consultations. Il est ouvert et fermé par Angular : le menu du thème
 * (classe « dropdown », géré par dropdown.js) levait une erreur et ne s'ouvrait pas en v0.
 */
@Component({
  selector: 'app-filtres-consultations',
  template: `
    Filters<span *ngIf="filtre !== 'All'" class="ml-1 text-primary">({{ filtre }})</span>
    <div class="relative ml-1">
      <button type="button" class="w-5 h-5 block" aria-label="Filters" [attr.aria-expanded]="ouvert"
              (click)="ouvert = !ouvert">
        <i class="w-5 h-5 fa-solid fa-chevron-down"></i>
      </button>
      <ul *ngIf="ouvert" class="absolute left-0 z-50 mt-2 w-32 box p-2">
        <li *ngFor="let choix of options">
          <button type="button" class="dropdown-item w-full text-left" [class.font-medium]="choix === filtre"
                  (click)="choisir(choix)">{{ choix }}</button>
        </li>
      </ul>
    </div>
  `,
})
export class FiltresConsultationsComponent {
  @Input() filtre: FiltreConsultation = 'All';
  @Output() filtreChange = new EventEmitter<FiltreConsultation>();
  readonly options = FILTRES_CONSULTATION;
  ouvert = false;

  choisir(choix: FiltreConsultation): void {
    this.filtre = choix;
    this.ouvert = false;
    this.filtreChange.emit(choix);
  }
}
