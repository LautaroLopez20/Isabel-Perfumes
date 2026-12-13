import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Protege /admin (salvo /admin/login): sin sesión válida redirige al login.
 * La primera vez consulta GET /api/auth/me; después usa el estado en signals.
 */
export const authGuard: CanActivateFn = () => {
  const auth = inject(AuthService);
  const router = inject(Router);

  if (auth.isAuthenticated()) {
    return true;
  }
  return auth.checkSession().pipe(
    map((authenticated) =>
      authenticated ? true : router.createUrlTree(['/admin/login']),
    ),
  );
};
