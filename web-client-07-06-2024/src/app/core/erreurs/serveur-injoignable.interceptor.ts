import {
  HttpErrorResponse,
  HttpEvent,
  HttpHandler,
  HttpInterceptor,
  HttpRequest,
} from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable, catchError, throwError } from 'rxjs';

export const MESSAGE_SERVEUR_INJOIGNABLE = 'Server unreachable. Please try again later.';

// Requête sans réponse du serveur (status 0 : API arrêtée, réseau coupé, connexion fermée par le serveur, comme pour
// une requête trop grosse dans docs/mesures/v0/defauts/defaut-envoi-domiciliation-v0.md). HttpClient met alors un
// ProgressEvent dans « error », et la boucle « for … in err.error » des composants y lit isTrusted : le message
// affiché était « An error occurred: true ». L'intercepteur remplace ce corps par un message lisible (action 5) ;
// les composants ne changent pas. Source : https://v15.angular.io/guide/http-intercept-requests-and-responses
@Injectable()
export class ServeurInjoignableInterceptor implements HttpInterceptor {
  intercept(requete: HttpRequest<unknown>, suivant: HttpHandler): Observable<HttpEvent<unknown>> {
    return suivant.handle(requete).pipe(
      catchError((erreur: unknown) => {
        if (erreur instanceof HttpErrorResponse && erreur.status === 0) {
          return throwError(
            () =>
              new HttpErrorResponse({
                error: { message: MESSAGE_SERVEUR_INJOIGNABLE },
                headers: erreur.headers,
                status: 0,
                statusText: erreur.statusText,
                url: erreur.url ?? undefined,
              })
          );
        }
        return throwError(() => erreur);
      })
    );
  }
}
