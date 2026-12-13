import { HttpErrorResponse } from '@angular/common/http';
import { extractApiError } from './http-error.util';

function httpError(status: number, error: unknown): HttpErrorResponse {
  return new HttpErrorResponse({
    status,
    statusText: 'Error',
    url: '/api/public/perfumes',
    error,
  });
}

describe('extractApiError', () => {
  it('prefers the backend { mensaje } body over the generic status message', () => {
    // El backend responde siempre { status, mensaje }: ese texto es el útil.
    const error = httpError(404, {
      status: 404,
      mensaje: 'El perfume solicitado no existe.',
    });

    expect(extractApiError(error)).toBe('El perfume solicitado no existe.');
  });

  it('returns the connection message for status 0 (server unreachable)', () => {
    const error = httpError(0, new ProgressEvent('error'));

    expect(extractApiError(error)).toBe(
      'No se pudo conectar con el servidor. Revisá que esté en ejecución.',
    );
  });

  it('returns the session-expired message for 401 without a body', () => {
    expect(extractApiError(httpError(401, null))).toBe(
      'Tu sesión expiró. Ingresá nuevamente.',
    );
  });

  it('returns the permission message for 403 without a body', () => {
    expect(extractApiError(httpError(403, null))).toBe(
      'No tenés permiso para realizar esta operación.',
    );
  });

  it('returns the not-found message for 404 without a body', () => {
    expect(extractApiError(httpError(404, null))).toBe(
      'No se encontró el recurso solicitado.',
    );
  });

  it('returns the server-problem message for 500 and above', () => {
    expect(extractApiError(httpError(500, null))).toBe(
      'El servidor tuvo un problema. Intentá de nuevo en unos minutos.',
    );
    expect(extractApiError(httpError(503, null))).toBe(
      'El servidor tuvo un problema. Intentá de nuevo en unos minutos.',
    );
  });

  it('falls back to the generic message when the body has no usable mensaje', () => {
    // status 400 no tiene mensaje propio en el util: aplica el fallback.
    expect(extractApiError(httpError(400, null))).toBe(
      'Ocurrió un error. Intentá de nuevo.',
    );
    expect(extractApiError(httpError(400, { status: 400 }))).toBe(
      'Ocurrió un error. Intentá de nuevo.',
    );
    expect(extractApiError(httpError(400, { mensaje: '   ' }))).toBe(
      'Ocurrió un error. Intentá de nuevo.',
    );
  });

  it('falls back to the generic message for a non-HTTP error', () => {
    expect(extractApiError(new Error('boom'))).toBe(
      'Ocurrió un error. Intentá de nuevo.',
    );
  });

  it('uses the caller-provided fallback for non-HTTP errors', () => {
    expect(extractApiError(new Error('boom'), 'No se pudo guardar.')).toBe(
      'No se pudo guardar.',
    );
  });
});
