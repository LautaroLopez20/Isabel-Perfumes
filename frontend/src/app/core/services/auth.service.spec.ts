import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AuthService } from './auth.service';

describe('AuthService', () => {
  let auth: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    auth = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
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
