import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { Observable, of } from 'rxjs';
import { AuthService } from '../services/auth.service';
import { authGuard } from './auth.guard';

type GuardResult = boolean | UrlTree | Observable<boolean | UrlTree>;

function runGuard(): GuardResult {
  return TestBed.runInInjectionContext(() =>
    authGuard(
      {} as ActivatedRouteSnapshot,
      {} as RouterStateSnapshot,
    ),
  ) as GuardResult;
}

function firstValue(result: GuardResult): boolean | UrlTree {
  if (typeof result === 'boolean' || result instanceof UrlTree) {
    return result;
  }
  let value: boolean | UrlTree | undefined;
  (result as Observable<boolean | UrlTree>).subscribe((next) => {
    value = next;
  });
  if (value === undefined) {
    throw new Error('The guard did not emit a result');
  }
  return value;
}

describe('authGuard', () => {
  let authenticated: boolean;
  const checkSession = vi.fn();

  beforeEach(() => {
    authenticated = false;
    checkSession.mockReset();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: AuthService,
          useValue: {
            isAuthenticated: () => authenticated,
            checkSession,
          },
        },
      ],
    });
  });

  it('allows navigation without checking the session when the admin is already authenticated', () => {
    authenticated = true;
    // Sesión ya resuelta: no debe volver a pedir GET /api/auth/me.
    const result = runGuard();

    expect(firstValue(result)).toBe(true);
    expect(checkSession).not.toHaveBeenCalled();
  });

  it('redirects to /admin/login when the session check says there is no session', () => {
    authenticated = false;
    checkSession.mockReturnValue(of(false));

    const value = firstValue(runGuard());

    expect(checkSession).toHaveBeenCalledTimes(1);
    expect(value).toBeInstanceOf(UrlTree);
    expect((value as UrlTree).toString()).toBe('/admin/login');
  });

  it('allows navigation when the session check authenticates the admin', () => {
    authenticated = false;
    checkSession.mockReturnValue(of(true));

    expect(firstValue(runGuard())).toBe(true);
    expect(checkSession).toHaveBeenCalledTimes(1);
  });
});
