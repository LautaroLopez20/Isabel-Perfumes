import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, map } from 'rxjs';
import {
  ExportedFile,
  ExportFormat,
  ImportCommitResponse,
  ImportRow,
} from '../models/transfer.model';
import { filenameFromDisposition } from '../utils/download.util';

/**
 * API de import/export del panel:
 * - preview/commit: multipart con campo `file`.
 * - exportCatalog: descarga del catálogo en JSON o CSV como blob.
 */
@Injectable({ providedIn: 'root' })
export class TransferAdminService {
  private readonly http = inject(HttpClient);

  /** Vista previa obligatoria: parsea y resuelve sin escribir nada. */
  preview(file: File): Observable<ImportRow[]> {
    return this.http.post<ImportRow[]>(
      '/api/admin/import/preview',
      this.toFormData(file),
    );
  }

  /** Confirma la importación: guarda solo las filas válidas. */
  commit(file: File): Observable<ImportCommitResponse> {
    return this.http.post<ImportCommitResponse>(
      '/api/admin/import/commit',
      this.toFormData(file),
    );
  }

  /** GET /api/admin/export?format=json|csv como blob descargable. */
  exportCatalog(format: ExportFormat): Observable<ExportedFile> {
    return this.http
      .get('/api/admin/export', {
        params: { format },
        observe: 'response',
        responseType: 'blob',
      })
      .pipe(
        map((response) => ({
          blob: response.body ?? new Blob(),
          filename:
            filenameFromDisposition(
              response.headers.get('content-disposition'),
            ) ?? `perfumes.${format}`,
        })),
      );
  }

  private toFormData(file: File): FormData {
    const data = new FormData();
    data.append('file', file, file.name);
    return data;
  }
}
