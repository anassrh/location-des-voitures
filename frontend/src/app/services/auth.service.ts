import { HttpClient } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { catchError, defer, finalize, map, of, switchMap, tap, throwError } from 'rxjs';
import { Identifiants, Inscription, Role, Utilisateur } from '../models/models';

@Injectable({ providedIn: 'root' })
export class AuthService {
  utilisateur: Utilisateur | null = null;
  sessionEnCours = false;
  private versionSession = 0;

  constructor(private http: HttpClient) {}

  register(inscription: Inscription) { return this.http.post<Utilisateur>('/api/auth/register', inscription); }

  login(identifiants: Identifiants) {
    return defer(() => {
      if (this.sessionEnCours) return throwError(() => new Error('Une opération de session est en cours.'));
      this.sessionEnCours = true;
      this.versionSession++;
      return this.http.post<Utilisateur>('/api/auth/login', identifiants).pipe(
        switchMap(compte => {
          this.versionSession++;
          this.utilisateur = null;
          return this.getCurrentUser(compte.id);
        }),
        finalize(() => this.sessionEnCours = false)
      );
    });
  }

  getCurrentUser(compteAttendu?: number) {
    const version = this.versionSession;
    return this.http.get<Utilisateur>('/api/utilisateurs/me').pipe(
      map(utilisateur => {
        if (version !== this.versionSession) return null;
        this.utilisateur = compteAttendu === undefined || utilisateur.id === compteAttendu ? utilisateur : null;
        return this.utilisateur;
      }),
      catchError(error => {
        if (version === this.versionSession) this.utilisateur = null;
        if (error.status === 401 || error.status === 403) return of(null);
        throw error;
      })
    );
  }

  logout() {
    return defer(() => {
      if (this.sessionEnCours) return throwError(() => new Error('Une opération de session est en cours.'));
      this.sessionEnCours = true;
      this.versionSession++;
      return this.http.post<void>('/api/auth/logout', null).pipe(
        tap(() => {
          this.versionSession++;
          this.utilisateur = null;
        }),
        finalize(() => this.sessionEnCours = false)
      );
    });
  }

  isLoggedIn() { return this.utilisateur !== null; }
  hasRole(...roles: Role[]) { return this.utilisateur !== null && roles.includes(this.utilisateur.role); }
}
