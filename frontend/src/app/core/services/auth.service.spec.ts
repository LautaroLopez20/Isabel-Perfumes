import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let auth: AuthService;
  let httpMock: HttpTestingController;
  let navigate: ReturnType<typeof vi.fn>;

  beforeEach(() => {
    navigate = vi.fn().mockResolvedValue(true);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: Router, useValue: { navigate } },
      ],
    });
    auth = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('logs in with POST /api/auth/login sending {username,password} and stores the admin session', () => {
    let loggedUser: { username: string } | undefined;
    auth.login('isabel', 'secreta123').subscribe((user) => {
      loggedUser = user;
    });

    const request = httpMock.expectOne('/api/auth/login');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({
      username: 'isabel',
      password: 'secreta123',
    });

    request.flush({ username: 'isabel' });

    expect(loggedUser).toEqual({ username: 'isabel' });
    expect(auth.user()).toEqual({ username: 'isabel' });
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.sessionChecked()).toBe(true);
  });

  it('checks the session with GET /api/auth/me and marks sessionChecked on success', () => {
    let result: boolean | undefined;
    auth.checkSession().subscribe((authenticated) => {
      result = authenticated;
    });

    const request = httpMock.expectOne('/api/auth/me');
    expect(request.request.method).toBe('GET');
    request.flush({ username: 'isabel' });

    expect(result).toBe(true);
    expect(auth.user()).toEqual({ username: 'isabel' });
    expect(auth.isAuthenticated()).toBe(true);
    expect(auth.sessionChecked()).toBe(true);
  });

  it('logs out with POST /api/auth/logout, clears the state and navigates to /admin/login', () => {
    auth.login('isabel', 'secreta123').subscribe();
    httpMock.expectOne('/api/auth/login').flush({ username: 'isabel' });
    expect(auth.isAuthenticated()).toBe(true);

    auth.logout().subscribe();

    const request = httpMock.expectOne('/api/auth/logout');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toBeNull();
    request.flush(null);

    expect(auth.user()).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.sessionChecked()).toBe(true);
    expect(navigate).toHaveBeenCalledWith(['/admin/login']);
  });

  it('changes the password with PUT /api/auth/password and the exact request body', () => {
    const body = {
      currentPassword: 'vieja1234',
      newPassword: 'nueva5678',
    };
    let response: { username: string } | undefined;
    auth.changePassword(body).subscribe((result) => {
      response = result;
    });

    const request = httpMock.expectOne('/api/auth/password');
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toEqual({
      currentPassword: 'vieja1234',
      newPassword: 'nueva5678',
    });

    request.flush({ username: 'isabel' });
    expect(response).toEqual({ username: 'isabel' });
  });

  it('ends the session locally without any HTTP call', () => {
    auth.login('isabel', 'secreta123').subscribe();
    httpMock.expectOne('/api/auth/login').flush({ username: 'isabel' });
    expect(auth.isAuthenticated()).toBe(true);

    auth.endSession();

    expect(auth.user()).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
    expect(auth.sessionChecked()).toBe(true);
    httpMock.expectNone('/api/auth/logout');
    // No debe navegar: la redirección la maneja el interceptor.
    expect(navigate).not.toHaveBeenCalled();
  });

  it('re-requests GET /api/auth/me after a network error instead of caching the admin as logged out', () => {
    let firstResult: boolean | undefined;
    auth.checkSession().subscribe((authenticated) => {
      firstResult = authenticated;
    });

    const firstRequest = httpMock.expectOne('/api/auth/me');
    expect(firstRequest.request.method).toBe('GET');
    // Status 0: el backend no respondió (sin red / servidor caído).
    firstRequest.error(new ProgressEvent('error'));

    expect(firstResult).toBe(false);

    // La sesión no se verificó de verdad: al reintentar debe volver a consultar
    // al backend en vez de responder desde el cache de "deslogueado".
    let secondResult: boolean | undefined;
    auth.checkSession().subscribe((authenticated) => {
      secondResult = authenticated;
    });

    const secondRequest = httpMock.expectOne('/api/auth/me');
    expect(secondRequest.request.method).toBe('GET');
    secondRequest.flush({ username: 'isabel' });

    expect(secondResult).toBe(true);
    expect(auth.isAuthenticated()).toBe(true);
  });
});
