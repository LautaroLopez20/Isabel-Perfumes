import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, catchError, map, of, shareReplay, tap } from 'rxjs';
import {
  PasswordChangeRequest,
  PasswordChangeResponse,
  SessionUser,
} from '../models/auth.model';

/**
 * Sesión del único administrador.
 * - login(): POST /api/auth/login (cookie de sesión HttpOnly).
 * - checkSession(): GET /api/auth/me, cacheada hasta que la sesión cambie.
 * - logout(): POST /api/auth/logout + navegación al login.
 * - endSession(): la llama el interceptor ante un 401 de la API.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);

  private readonly userSignal = signal<SessionUser | null>(null);
  private readonly sessionCheckedSignal = signal(false);
  private sessionCheck$: Observable<boolean> | null = null;

  /** Usuario autenticado o null. */
  readonly user = this.userSignal.asReadonly();
  /** true cuando ya se resolvió (o se descartó) la sesión actual. */
  readonly sessionChecked = this.sessionCheckedSignal.asReadonly();
  readonly isAuthenticated = computed(() => this.userSignal() !== null);

  login(username: string, password: string): Observable<SessionUser> {
    return this.http
      .post<SessionUser>('/api/auth/login', { username, password })
      .pipe(
        tap((user) => {
          this.userSignal.set(user);
          this.sessionCheckedSignal.set(true);
          this.sessionCheck$ = null;
        }),
      );
  }

  /**
   * Verifica la sesión contra el backend. Mientras la sesión siga vigente
   * devuelve true sin volver a consultar.
   */
  checkSession(): Observable<boolean> {
    if (this.sessionCheckedSignal()) {
      return of(this.userSignal() !== null);
    }
    if (!this.sessionCheck$) {
      this.sessionCheck$ = this.http.get<SessionUser>('/api/auth/me').pipe(
        map((user) => {
          this.userSignal.set(user);
          this.sessionCheckedSignal.set(true);
          return true;
        }),
        catchError(() => {
          this.clearSession();
          return of(false);
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.sessionCheck$;
  }

  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null).pipe(
      tap(() => {
        this.clearSession();
        void this.router.navigate(['/admin/login']);
      }),
    );
  }

  /**
   * Cambia la contraseña del único administrador (PUT /api/auth/password).
   * Un 401 acá significa "la contraseña actual es incorrecta" o sesión
   * vencida: el interceptor no cierra la sesión ante este endpoint para que
   * la pantalla pueda mostrar el motivo (ver auth.interceptor.ts).
   */
  changePassword(
    request: PasswordChangeRequest,
  ): Observable<PasswordChangeResponse> {
    return this.http.put<PasswordChangeResponse>(
      '/api/auth/password',
      request,
    );
  }

  /** Lo invoca el interceptor cuando la API responde 401. */
  endSession(): void {
    this.clearSession();
  }

  private clearSession(): void {
    this.userSignal.set(null);
    this.sessionCheckedSignal.set(true);
    this.sessionCheck$ = null;
  }
}
