import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ImagenAdmin, ImagenOrdenRequest } from '../models/imagen.model';
import { Metricas } from '../models/metricas.model';
import { PageResponse } from '../models/page-response.model';
import {
  EtiquetaChanges,
  PerfumeAdmin,
  PerfumeListFilters,
  PerfumeRequest,
} from '../models/perfume.model';

/** API del panel: catálogo (CRUD/listado/filtros), stock, etiquetas, fotos y métricas. */
@Injectable({ providedIn: 'root' })
export class PerfumeAdminService {
  private readonly http = inject(HttpClient);

  list(filters: PerfumeListFilters = {}): Observable<PageResponse<PerfumeAdmin>> {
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
    if (filters.stock) {
      params = params.set('stock', filters.stock);
    }
    if (filters.conFoto != null) {
      params = params.set('conFoto', String(filters.conFoto));
    }
    params = params.set('page', filters.page ?? 0);
    params = params.set('size', filters.size ?? 10);
    return this.http.get<PageResponse<PerfumeAdmin>>('/api/admin/perfumes', {
      params,
    });
  }

  metricas(): Observable<Metricas> {
    return this.http.get<Metricas>('/api/admin/metricas');
  }

  get(id: number): Observable<PerfumeAdmin> {
    return this.http.get<PerfumeAdmin>(`/api/admin/perfumes/${id}`);
  }

  create(request: PerfumeRequest): Observable<PerfumeAdmin> {
    return this.http.post<PerfumeAdmin>('/api/admin/perfumes', request);
  }

  update(id: number, request: PerfumeRequest): Observable<PerfumeAdmin> {
    return this.http.put<PerfumeAdmin>(`/api/admin/perfumes/${id}`, request);
  }

  // Imágenes (Cloudinary) por perfume

  imagenes(perfumeId: number): Observable<ImagenAdmin[]> {
    return this.http.get<ImagenAdmin[]>(
      `/api/admin/perfumes/${perfumeId}/imagenes`,
    );
  }

  /** Sube una o varias fotos (multipart, campo `files`). */
  uploadImagenes(perfumeId: number, files: File[]): Observable<ImagenAdmin[]> {
    const data = new FormData();
    for (const file of files) {
      data.append('files', file, file.name);
    }
    return this.http.post<ImagenAdmin[]>(
      `/api/admin/perfumes/${perfumeId}/imagenes`,
      data,
    );
  }

  reorderImagenes(
    perfumeId: number,
    request: ImagenOrdenRequest,
  ): Observable<ImagenAdmin[]> {
    return this.http.put<ImagenAdmin[]>(
      `/api/admin/perfumes/${perfumeId}/imagenes/orden`,
      request,
    );
  }

  removeImagen(imagenId: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/imagenes/${imagenId}`);
  }

  updateStock(id: number, stock: number): Observable<PerfumeAdmin> {
    return this.http.patch<PerfumeAdmin>(
      `/api/admin/perfumes/${id}/stock`,
      { stock },
    );
  }

  updateEtiquetas(
    id: number,
    changes: EtiquetaChanges,
  ): Observable<PerfumeAdmin> {
    return this.http.patch<PerfumeAdmin>(
      `/api/admin/perfumes/${id}/etiquetas`,
      changes,
    );
  }

  remove(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/perfumes/${id}`);
  }
}
