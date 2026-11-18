import { HttpErrorResponse, HttpEventType, HttpInterceptorFn, HttpRequest, HttpXsrfTokenExtractor } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, filter, switchMap, throwError } from 'rxjs';

export const csrfInterceptor: HttpInterceptorFn = (request, next) => {
  if (!request.url.startsWith('/api/') || !['POST', 'PUT', 'DELETE'].includes(request.method)) {
    return next(request);
  }

  const jeton = inject(HttpXsrfTokenExtractor);
  const envoyer = () => {
    const valeur = jeton.getToken();
    if (!valeur) return throwError(() => new HttpErrorResponse({
      status: 403, error: { detail: 'Le jeton de sécurité est indisponible. Rechargez la page.' }
    }));
    return next(request.clone({ setHeaders: { 'X-XSRF-TOKEN': valeur } }));
  };
  const initialiser = () => next(new HttpRequest('GET', '/api/auth/csrf')).pipe(
    filter(event => event.type === HttpEventType.Response),
    switchMap(envoyer)
  );

  return (jeton.getToken() ? envoyer() : initialiser()).pipe(
    catchError(error => {
      // Spring Security a rejeté la requête avant son traitement. Un seul nouvel essai est sûr.
      if (error instanceof HttpErrorResponse && error.headers.get('X-CSRF-Refused') === 'true') {
        return initialiser();
      }
      return throwError(() => error);
    })
  );
};
