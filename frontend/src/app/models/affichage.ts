import { HttpErrorResponse } from '@angular/common/http';

export function messageErreur(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) return 'Une erreur inattendue est survenue.';
  if (typeof error.error?.detail === 'string') return error.error.detail;
  switch (error.status) {
    case 0: case 502: case 503: case 504: return 'Le service est momentanément inaccessible. Réessayez dans un instant.';
    case 400: return 'Vérifiez les informations saisies.';
    case 401: return 'Connexion requise ou identifiants incorrects.';
    case 403: return 'Cette action est interdite. Vérifiez votre session et vos droits.';
    case 404: return 'La ressource demandée est introuvable.';
    case 409: return 'Cette action entre en conflit avec les données existantes.';
    default: return 'Le service a rencontré une erreur. Réessayez dans un instant.';
  }
}

export function dateAujourdhui(): string {
  const maintenant = new Date();
  return new Date(maintenant.getTime() - maintenant.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
}

export function nombreJours(debut: string, fin: string): number {
  return debut && fin ? (Date.parse(fin) - Date.parse(debut)) / 86400000 : 0;
}

export function periodeValide(debut: string, fin: string): boolean {
  return debut >= dateAujourdhui() && nombreJours(debut, fin) > 0;
}

export function remplacerPhoto(event: Event): void {
  if (event.target instanceof HTMLImageElement && !event.target.src.endsWith('/vehicule.svg')) {
    event.target.src = '/vehicule.svg';
  }
}
