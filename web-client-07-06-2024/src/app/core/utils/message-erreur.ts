// Construction du message d'erreur affiché à partir du corps d'une réponse HTTP en erreur (action 23).
// Remplace la boucle « for … in » sur err.error, filtrée sur les clés propres, recopiée dans le client :
// même texte à l'octet près (valeurs des clés propres, dans le même ordre, chacune suivie d'une espace).

export const PREFIXE_MESSAGE_ERREUR = 'An error occurred: ';

export function messageDuCorps(corps: unknown): string {
  if (corps === null || corps === undefined) {
    return '';
  }
  return Object.values(corps)
    .map((valeur) => `${valeur} `)
    .join('');
}
