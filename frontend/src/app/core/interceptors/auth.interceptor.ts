import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { AuthService } from '../services/auth.service';

/**
 * Adjunta withCredentials a toda petición (cookie de sesión) y ante un 401
 * de la API cierra la sesión y redirige a /admin/login.
 * Excepciones: /api/auth/login (el login propio muestra su error),
 * /api/auth/me (el guard ya decide la redirección) y /api/auth/password
 * (un 401 ahí es "la contraseña actual es incorrecta", no una sesión
 * vencida: la pantalla de cuenta muestra el motivo; si la sesión venció de
 * verdad, esa pantalla la cierra ella misma).
 */
export const authInterceptor: HttpInterceptorFn = (req, next) => {
  // inject() debe correr en contexto de inyección, no dentro del catchError.
  const auth = inject(AuthService);
  const router = inject(Router);

  const AUTH_EXCEPTIONS = new Set(['/api/auth/login', '/api/auth/me', '/api/auth/password']);

  const request = req.clone({ withCredentials: true });

  return next(request).pipe(
    catchError((error: unknown) => {
      const urlExactMatch = AUTH_EXCEPTIONS.has(request.url);

      if (
        error instanceof HttpErrorResponse &&
        error.status === 401 &&
        request.url.startsWith('/api/') &&
        !urlExactMatch
      ) {
        auth.endSession();
        void router.navigate(['/admin/login']);
      }
      return throwError(() => error);
    }),
  );
};
