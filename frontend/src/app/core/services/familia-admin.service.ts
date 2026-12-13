import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { Familia, FamiliaRequest } from '../models/familia.model';

/**
 * CRUD de familias olfativas del panel (GET/POST/PUT/DELETE
 * /api/admin/familias). DELETE responde 409 si la familia está en uso.
 */
@Injectable({ providedIn: 'root' })
export class FamiliaAdminService {
  private readonly http = inject(HttpClient);

  list(): Observable<Familia[]> {
    return this.http.get<Familia[]>('/api/admin/familias');
  }

  create(request: FamiliaRequest): Observable<Familia> {
    return this.http.post<Familia>('/api/admin/familias', request);
  }

  update(id: number, request: FamiliaRequest): Observable<Familia> {
    return this.http.put<Familia>(`/api/admin/familias/${id}`, request);
  }

  remove(id: number): Observable<void> {
    return this.http.delete<void>(`/api/admin/familias/${id}`);
  }
}
