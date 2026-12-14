import { Pipe, PipeTransform } from '@angular/core';
import { FiltreConsultation, filtrerConsultations } from './filtre-consultations';

/** Utilisation : *ngFor="let item of liste | filtreConsultations : recherche : filtre". */
@Pipe({ name: 'filtreConsultations' })
export class FiltreConsultationsPipe implements PipeTransform {
  transform(items: any[] | null | undefined, recherche: string, filtre: FiltreConsultation): any[] {
    return filtrerConsultations(items, recherche, filtre);
  }
}
