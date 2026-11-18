import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { catchError, map, of } from 'rxjs';
import { Role } from '../models/models';
import { AuthService } from '../services/auth.service';

export const sessionGuard: CanActivateFn = (route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const roles: Role[] | undefined = route.data['roles'];
  return auth.getCurrentUser().pipe(
    map(utilisateur => {
      if (!utilisateur) return router.createUrlTree(['/connexion'], { queryParams: { retour: state.url } });
      if (roles && !roles.includes(utilisateur.role)) return router.createUrlTree(['/acces-refuse']);
      return true;
    }),
    catchError(() => of(router.createUrlTree(['/connexion'], { queryParams: { retour: state.url, indisponible: 1 } })))
  );
};
