import { TestBed } from '@angular/core/testing';
import {
  HttpClient,
  provideHttpClient,
  withInterceptors,
} from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { Router } from '@angular/router';
import { AuthService } from '../services/auth.service';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  const endSession = vi.fn();
  const navigate = vi.fn().mockResolvedValue(true);

  beforeEach(() => {
    endSession.mockClear();
    navigate.mockClear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { endSession } },
        { provide: Router, useValue: { navigate } },
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('ends the session on a 401 from /api/auth/login-history', () => {
    let receivedError: unknown;
    http.get('/api/auth/login-history').subscribe({
      error: (error: unknown) => {
        receivedError = error;
      },
    });

    httpMock
      .expectOne('/api/auth/login-history')
      .flush(null, { status: 401, statusText: 'Unauthorized' });

    // Solo /api/auth/login es una excepción: login-history termina en "login"
    // pero no es el endpoint de login, así que un 401 ahí es sesión vencida.
    expect(endSession).toHaveBeenCalledTimes(1);
    expect(navigate).toHaveBeenCalledWith(['/admin/login']);
    expect(receivedError).toBeTruthy();
  });

  it('ends the session on a 401 from an admin endpoint', () => {
    http.get('/api/admin/perfumes').subscribe({ error: () => undefined });

    httpMock
      .expectOne('/api/admin/perfumes')
      .flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(endSession).toHaveBeenCalledTimes(1);
    expect(navigate).toHaveBeenCalledWith(['/admin/login']);
  });
});
