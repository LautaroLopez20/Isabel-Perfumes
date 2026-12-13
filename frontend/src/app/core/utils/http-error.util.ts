import { HttpErrorResponse } from '@angular/common/http';
import { ApiError } from '../models/api-error.model';

/**
 * Extrae un mensaje legible (es-AR) de un error de la API.
 * El backend responde siempre { status, mensaje } en el cuerpo.
 */
export function extractApiError(
  error: unknown,
  fallback = 'Ocurrió un error. Intentá de nuevo.',
): string {
  if (error instanceof HttpErrorResponse) {
    const body: unknown = error.error;
    if (body && typeof body === 'object' && 'mensaje' in body) {
      const mensaje = (body as ApiError).mensaje;
      if (typeof mensaje === 'string' && mensaje.trim().length > 0) {
        return mensaje;
      }
    }
    if (error.status === 0) {
      return 'No se pudo conectar con el servidor. Revisá que esté en ejecución.';
    }
    if (error.status === 401) {
      return 'Tu sesión expiró. Ingresá nuevamente.';
    }
    if (error.status === 403) {
      return 'No tenés permiso para realizar esta operación.';
    }
    if (error.status === 404) {
      return 'No se encontró el recurso solicitado.';
    }
    if (error.status >= 500) {
      return 'El servidor tuvo un problema. Intentá de nuevo en unos minutos.';
    }
  }
  return fallback;
}
