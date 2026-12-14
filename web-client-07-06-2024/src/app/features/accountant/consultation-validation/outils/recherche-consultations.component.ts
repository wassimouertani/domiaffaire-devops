import { Component, EventEmitter, Input, Output } from '@angular/core';

/** Champ « Search » et bouton « Print » des 4 listes de consultations (défaut corrigé par l'action 22). */
@Component({
  selector: 'app-recherche-consultations',
  template: `
    <div class="intro-y flex flex-col-reverse sm:flex-row items-center">
      <div class="w-full sm:w-auto relative mr-auto mt-3 sm:mt-0">
        <i class="fa-solid fa-magnifying-glass w-4 h-4 absolute my-auto inset-y-0 ml-3 left-0 z-10 text-slate-500"></i>
        <input type="text" class="form-control w-full sm:w-64 box px-10" placeholder="Search mail"
               [value]="recherche" (input)="chercher($event)" />
      </div>
      <div class="w-full sm:w-auto flex">
        <button type="button" class="btn btn-primary shadow-md mr-2" (click)="imprimer()">Print</button>
      </div>
    </div>
  `,
})
export class RechercheConsultationsComponent {
  @Input() recherche = '';
  @Output() rechercheChange = new EventEmitter<string>();

  chercher(evenement: Event): void {
    this.recherche = (evenement.target as HTMLInputElement).value;
    this.rechercheChange.emit(this.recherche);
  }

  /** Impression de la page par le navigateur (Print n'avait aucune action en v0). */
  imprimer(): void {
    window.print();
  }
}
