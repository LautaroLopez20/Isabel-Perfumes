import { Component, computed, inject, signal } from '@angular/core';
import { Subscription } from 'rxjs';
import { RouterLink } from '@angular/router';
import { PrimeTemplate } from 'primeng/api';
import { TableModule } from 'primeng/table';
import {
  ExportFormat,
  ImportCommitResponse,
  ImportRow,
} from '../../../../core/models/transfer.model';
import { TransferAdminService } from '../../../../core/services/transfer-admin.service';
import { downloadBlob } from '../../../../core/utils/download.util';
import { formatArs } from '../../../../core/utils/format.util';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ConfirmService } from '../../../../shared/services/confirm.service';
import { ToastService } from '../../../../shared/services/toast.service';

/** Tamaño máximo aceptado por el backend (10 MB). */
const MAX_FILE_BYTES = 10 * 1024 * 1024;

/** Validación en el cliente antes de llamar a la API (mismos límites). */
function validateImportFile(file: File): string | null {
  const name = file.name.toLowerCase();
  if (!name.endsWith('.json') && !name.endsWith('.csv')) {
    return 'Elegí un archivo con extensión .json o .csv.';
  }
  if (file.size > MAX_FILE_BYTES) {
    return 'El archivo supera el tamaño máximo de 10 MB.';
  }
  return null;
}

/**
 * Import/export del catálogo (/admin/import-export).
 * La vista previa es obligatoria (SPEC 9): nada se importa hasta que el
 * administrador confirma con el mismo archivo.
 */
@Component({
  selector: 'app-admin-import-export',
  templateUrl: './import-export.component.html',
  styleUrl: './import-export.component.scss',
  imports: [RouterLink, TableModule, PrimeTemplate],
})
export class ImportExportComponent {
  private readonly transfer = inject(TransferAdminService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);

  /** Archivo elegido: es el mismo que se envía al preview y al commit. */
  readonly file = signal<File | null>(null);
  readonly rows = signal<ImportRow[]>([]);
  readonly previewing = signal(false);
  readonly previewError = signal<string | null>(null);
  readonly committing = signal(false);
  readonly commitResult = signal<ImportCommitResponse | null>(null);
  readonly exporting = signal<ExportFormat | null>(null);

  private previewSubscription = new Subscription();

  /** Helpers para la plantilla. */
  readonly formatArs = formatArs;

  readonly counts = computed(() => {
    const result = { crear: 0, actualizar: 0, error: 0 };
    for (const row of this.rows()) {
      if (row.estado === 'CREAR') {
        result.crear++;
      } else if (row.estado === 'ACTUALIZAR') {
        result.actualizar++;
      } else {
        result.error++;
      }
    }
    return result;
  });

  /** Filas que el commit llegaría a importar. */
  readonly validRowCount = computed(
    () => this.rows().filter((row) => row.estado !== 'ERROR').length,
  );

  readonly canCommit = computed(() => this.validRowCount() > 0);

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0] ?? null;
    // Se limpia el input para poder volver a elegir el mismo archivo.
    input.value = '';
    if (!file) {
      return;
    }

    // Cancelamos la suscripción preview anterior para evitar respuestas
    // fuera de orden si se elige un archivo nuevo mientras la petición
    // anterior aún está en vuelo.
    this.previewSubscription.unsubscribe();

    const validationError = validateImportFile(file);
    if (validationError) {
      this.resetPreview();
      this.previewError.set(validationError);
      return;
    }

    this.resetPreview();
    this.file.set(file);
    this.preview(file);
  }

  async confirmImport(): Promise<void> {
    const file = this.file();
    if (!file || !this.canCommit() || this.committing()) {
      return;
    }
    const valid = this.validRowCount();
    const total = this.rows().length;
    const confirmed = await this.confirm.confirm({
      header: 'Confirmar importación',
      message: `Se importarán ${valid} ${valid === 1 ? 'fila válida' : 'filas válidas'} de ${total} de "${file.name}". Las filas con ERROR no se importan. Esta acción no se puede deshacer.`,
      confirmLabel: 'Importar',
      cancelLabel: 'Cancelar',
    });
    if (!confirmed) {
      return;
    }

    this.committing.set(true);
    this.transfer.commit(file).subscribe({
      next: (result) => {
        this.committing.set(false);
        this.commitResult.set(result);
        this.toast.success('Importación confirmada.');
        // Resetpeamos el estado para que el usuario deba seleccionar un
        // archivo nuevo antes de volver a comprometer. Evita reimportar
        // el mismo archivo y sobrescribir cambios posteriores de stock/precio.
        this.file.set(null);
        this.rows.set([]);
        this.previewError.set(null);
      },
      error: (err: unknown) => {
        this.committing.set(false);
        this.toast.error(
          extractApiError(err, 'No se pudo confirmar la importación.'),
        );
      },
    });
  }

  exportCatalog(format: ExportFormat): void {
    if (this.exporting()) {
      return;
    }
    this.exporting.set(format);
    this.transfer.exportCatalog(format).subscribe({
      next: (file) => {
        this.exporting.set(null);
        downloadBlob(file.blob, file.filename);
        this.toast.success(`Catálogo exportado en ${format.toUpperCase()}.`);
      },
      error: (err: unknown) => {
        this.exporting.set(null);
        this.toast.error(
          extractApiError(err, 'No se pudo exportar el catálogo.'),
        );
      },
    });
  }

  fileSizeLabel(file: File): string {
    if (file.size < 1024) {
      return `${file.size} B`;
    }
    if (file.size < 1024 * 1024) {
      return `${Math.round(file.size / 1024)} KB`;
    }
    return `${(file.size / (1024 * 1024)).toFixed(1)} MB`;
  }

  private resetPreview(): void {
    this.file.set(null);
    this.rows.set([]);
    this.previewError.set(null);
    this.commitResult.set(null);
  }

  private preview(file: File): void {
    // Cancelamos cualquier suscripción previa antes de suscribirnos.
    this.previewSubscription.unsubscribe();
    this.previewing.set(true);
    this.previewSubscription = this.transfer.preview(file).subscribe({
      next: (rows) => {
        this.rows.set(rows);
        this.previewing.set(false);
      },
      error: (err: unknown) => {
        this.previewing.set(false);
        this.previewError.set(
          extractApiError(
            err,
            'No se pudo procesar el archivo. Revisá que sea JSON o CSV válido.',
          ),
        );
      },
    });
  }
}
