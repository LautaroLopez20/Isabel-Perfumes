import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  Configuracion,
  ConfiguracionUpdate,
} from '../models/configuracion.model';

/**
 * Configuración global del panel (GET/PUT /api/admin/configuracion).
 * El PUT hace merge en el backend: null no modifica, "" limpia el valor.
 */
@Injectable({ providedIn: 'root' })
export class ConfiguracionAdminService {
  private readonly http = inject(HttpClient);

  get(): Observable<Configuracion> {
    return this.http.get<Configuracion>('/api/admin/configuracion');
  }

  update(request: ConfiguracionUpdate): Observable<Configuracion> {
    return this.http.put<Configuracion>('/api/admin/configuracion', request);
  }
}
