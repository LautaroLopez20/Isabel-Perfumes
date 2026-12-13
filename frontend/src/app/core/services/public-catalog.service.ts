import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable, catchError, shareReplay, throwError } from 'rxjs';
import { Familia } from '../models/familia.model';
import { PageResponse } from '../models/page-response.model';
import {
  PublicCatalogFilters,
  PublicConfig,
  PublicPerfume,
} from '../models/public-catalog.model';

/** Tanda por defecto del catálogo (SPEC: "Cargar más" en tandas de 24). */
export const PUBLIC_PAGE_SIZE = 24;

/** Límite de destacados de la home (SPEC: máximo 8). */
export const PUBLIC_DESTACADOS_LIMIT = 8;

/**
 * API pública del catálogo (GET /api/public/**): solo lectura, sin
 * autenticación. El orden del listado (disponibles primero, destacados →
 * nuevos → recientes) lo aplica el backend; acá solo se pide y presenta.
 */
@Injectable({ providedIn: 'root' })
export class PublicCatalogService {
  private readonly http = inject(HttpClient);

  /**
   * Configuración del sitio. Se cachea con shareReplay para que el layout
   * (footer) e Inicio compartan una sola petición por sesión; si falla, se
   * descacha para que el siguiente intento vuelva a consultar.
   */
  private configCache: Observable<PublicConfig> | null = null;

  config(): Observable<PublicConfig> {
    if (!this.configCache) {
      this.configCache = this.http.get<PublicConfig>('/api/public/config').pipe(
        catchError((err: unknown) => {
          this.configCache = null;
          return throwError(() => err);
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    }
    return this.configCache;
  }

  familias(): Observable<Familia[]> {
    return this.http.get<Familia[]>('/api/public/familias');
  }

  /** Nombres de marca existentes, para el select de filtros. */
  marcas(): Observable<string[]> {
    return this.http.get<string[]>('/api/public/marcas');
  }

  /**
   * Listado paginado con filtros. Solo se envían los filtros activos:
   * `disponible` en particular viaja únicamente en true (ausente o false
   * no oculta nada, según el contrato del backend).
   */
  list(
    filters: PublicCatalogFilters = {},
    page = 0,
    size = PUBLIC_PAGE_SIZE,
  ): Observable<PageResponse<PublicPerfume>> {
    let params = new HttpParams();
    const search = filters.search?.trim();
    if (search) {
      params = params.set('search', search);
    }
    if (filters.familiaId != null) {
      params = params.set('familiaId', filters.familiaId);
    }
    if (filters.genero) {
      params = params.set('genero', filters.genero);
    }
    const marca = filters.marca?.trim();
    if (marca) {
      params = params.set('marca', marca);
    }
    if (filters.disponible) {
      params = params.set('disponible', 'true');
    }
    if (filters.oferta) {
      params = params.set('oferta', 'true');
    }
    if (filters.replica) {
      params = params.set('replica', 'true');
    }
    params = params.set('page', page);
    params = params.set('size', size);
    return this.http.get<PageResponse<PublicPerfume>>('/api/public/perfumes', {
      params,
    });
  }

  /** Hasta `limit` destacados con stock (el backend limita a 8). */
  destacados(limit = PUBLIC_DESTACADOS_LIMIT): Observable<PublicPerfume[]> {
    return this.http.get<PublicPerfume[]>('/api/public/perfumes/destacados', {
      params: { limit },
    });
  }

  /** Detalle de una presentación (404 si no existe). */
  get(id: number): Observable<PublicPerfume> {
    return this.http.get<PublicPerfume>(`/api/public/perfumes/${id}`);
  }
}
