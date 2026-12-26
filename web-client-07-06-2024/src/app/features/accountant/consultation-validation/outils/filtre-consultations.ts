/** Choix du menu « Filters » des listes de consultations du comptable (action 22). */
export type FiltreConsultation = 'All' | 'None' | 'Accepted' | 'Rejected' | 'Validated';

export const FILTRES_CONSULTATION: FiltreConsultation[] = ['All', 'None', 'Accepted', 'Rejected', 'Validated'];

/** Texte où « Search » cherche : client, comptable, sujet et détails de la demande. */
function texteCherchable(item: any): string {
  const personnes = [item?.sentBy, item?.sentTo]
    .filter((p) => !!p)
    .map((p) => `${p.firstName ?? ''} ${p.lastName ?? ''} ${p.email ?? ''}`);
  return [...personnes, item?.subject ?? '', item?.details ?? ''].join(' ').toLowerCase();
}

/** « None » : pas encore de réponse ; « Validated » : demande traitée (acceptée ou refusée). */
function correspondAuFiltre(item: any, filtre: FiltreConsultation): boolean {
  switch (filtre) {
    case 'None':
      return item?.status === 'IN_PROGRESS';
    case 'Accepted':
      return item?.status === 'ACCEPTED';
    case 'Rejected':
      return item?.status === 'REJECTED';
    case 'Validated':
      return item?.status === 'ACCEPTED' || item?.status === 'REJECTED';
    default:
      return true;
  }
}

/** Filtre la liste déjà affichée, sans nouvel appel à l'API. */
export function filtrerConsultations(items: any[] | null | undefined, recherche: string,
                                     filtre: FiltreConsultation): any[] {
  const mots = (recherche ?? '').trim().toLowerCase();
  return (items ?? []).filter(
    (item) => correspondAuFiltre(item, filtre) && (!mots || texteCherchable(item).includes(mots))
  );
}
