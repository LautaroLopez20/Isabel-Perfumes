import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ImagenAdmin } from '../../../../core/models/imagen.model';
import { PerfumeAdmin } from '../../../../core/models/perfume.model';
import { PerfumeAdminService } from '../../../../core/services/perfume-admin.service';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ConfirmService } from '../../../../shared/services/confirm.service';
import { ToastService } from '../../../../shared/services/toast.service';

/** Reglas del backend (ImagenService): 5 fotos, JPG/PNG/WEBP, 10 MB. */
const MAX_FOTOS = 5;
const MAX_TAMANIO_BYTES = 10 * 1024 * 1024;
const TIPOS_PERMITIDOS = new Set([
  'image/jpeg',
  'image/jpg',
  'image/png',
  'image/webp',
]);
const EXTENSIONES_PERMITIDAS = new Set(['jpg', 'jpeg', 'png', 'webp']);

/** Archivo elegido todavía no subido, con su preview local. */
interface PendingFoto {
  /** Id único para trackear la lista en la plantilla. */
  id: number;
  file: File;
  url: string;
}

/**
 * Fotos de un perfume (/admin/perfumes/:id/fotos): listado con preview,
 * subida múltiple, marca de principal, reordenado y borrado con confirmación.
 */
@Component({
  selector: 'app-admin-perfume-photos',
  templateUrl: './perfume-photos.component.html',
  styleUrl: './perfume-photos.component.scss',
  imports: [RouterLink],
})
export class PerfumePhotosComponent implements OnInit {
  private readonly perfumes = inject(PerfumeAdminService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly route = inject(ActivatedRoute);

  readonly maxFotos = MAX_FOTOS;

  private readonly idParam = this.route.snapshot.paramMap.get('id');
  readonly perfumeId: number | null =
    this.idParam != null && /^\d+$/.test(this.idParam)
      ? Number(this.idParam)
      : null;

  readonly perfume = signal<PerfumeAdmin | null>(null);
  readonly imagenes = signal<ImagenAdmin[]>([]);
  readonly pending = signal<PendingFoto[]>([]);
  readonly loading = signal(false);
  readonly loadingPerfume = signal(false);
  readonly uploading = signal(false);
  readonly savingOrder = signal(false);
  readonly error = signal<string | null>(null);

  private pendingCounter = 0;

  /** Cupos libres para subir (5 en total, existentes + elegidos). */
  readonly puedeSubir = computed(
    () => this.imagenes().length + this.pending().length < MAX_FOTOS,
  );

  constructor() {
    this.destroyRef.onDestroy(() => {
      this.pending().forEach((foto) => URL.revokeObjectURL(foto.url));
    });
  }

  ngOnInit(): void {
    if (this.perfumeId == null) {
      this.error.set('Perfume no encontrado.');
      return;
    }
    this.loadPerfume();
    this.loadImagenes();
  }

  retry(): void {
    this.loadImagenes();
  }

  /** Sube los archivos elegidos (multipart, campo `files`). */
  upload(): void {
    const fotos = this.pending();
    if (this.perfumeId == null || fotos.length === 0 || this.uploading()) {
      return;
    }
    this.uploading.set(true);
    this.perfumes
      .uploadImagenes(
        this.perfumeId,
        fotos.map((foto) => foto.file),
      )
      .subscribe({
        next: () => {
          this.clearPending();
          this.uploading.set(false);
          this.toast.success('Fotos subidas correctamente.');
          this.loadImagenes();
        },
        error: (err: unknown) => {
          this.uploading.set(false);
          this.toast.error(extractApiError(err));
        },
      });
  }

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const seleccionados = input.files;
    const archivos: File[] = seleccionados
      ? Array.from(seleccionados)
      : [];
    // Permite volver a elegir los mismos archivos.
    input.value = '';
    if (archivos.length === 0) {
      return;
    }

    const rechazadas: string[] = [];
    const aceptadas: PendingFoto[] = [];
    let cupos = MAX_FOTOS - this.imagenes().length - this.pending().length;

    for (const file of archivos) {
      if (cupos <= 0) {
        rechazadas.push(`Máximo ${MAX_FOTOS} fotos por perfume.`);
        break;
      }
      if (!this.tipoPermitido(file)) {
        rechazadas.push(`"${file.name}": usá JPG, PNG o WEBP.`);
        continue;
      }
      if (file.size > MAX_TAMANIO_BYTES) {
        rechazadas.push(`"${file.name}": supera los 10 MB.`);
        continue;
      }
      aceptadas.push({
        id: ++this.pendingCounter,
        file,
        url: URL.createObjectURL(file),
      });
      cupos--;
    }

    rechazadas.forEach((mensaje) => this.toast.error(mensaje));
    if (aceptadas.length > 0) {
      this.pending.update((list) => [...list, ...aceptadas]);
    }
  }

  removePending(index: number): void {
    const foto = this.pending()[index];
    if (foto) {
      URL.revokeObjectURL(foto.url);
    }
    this.pending.update((list) => list.filter((_, i) => i !== index));
  }

  clearPending(): void {
    this.pending().forEach((foto) => URL.revokeObjectURL(foto.url));
    this.pending.set([]);
  }

  /** Marca una foto como principal (PUT de orden con la lista actual). */
  setPrincipal(imagen: ImagenAdmin): void {
    if (imagen.principal || this.savingOrder()) {
      return;
    }
    this.saveOrder([...this.imagenes()], imagen.id);
  }

  /** Mueve una foto un lugar a la izquierda (-1) o derecha (+1). */
  move(imagen: ImagenAdmin, dir: number): void {
    if (this.savingOrder()) {
      return;
    }
    const list = [...this.imagenes()];
    const from = list.findIndex((item) => item.id === imagen.id);
    const to = from + dir;
    if (from < 0 || to < 0 || to >= list.length) {
      return;
    }
    const tmp = list[from];
    list[from] = list[to];
    list[to] = tmp;
    const principalId = list.find((item) => item.principal)?.id ?? null;
    this.saveOrder(list, principalId);
  }

  async deleteImage(imagen: ImagenAdmin): Promise<void> {
    if (this.savingOrder()) {
      return;
    }
    const confirmed = await this.confirm.confirm({
      header: 'Eliminar foto',
      message:
        '¿Eliminar esta foto? Se borra también del servicio de imágenes y no se puede deshacer.',
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
      danger: true,
    });
    if (!confirmed) {
      return;
    }
    this.perfumes.removeImagen(imagen.id).subscribe({
      next: () => {
        this.toast.success('Foto eliminada.');
        this.loadImagenes();
      },
      error: (err: unknown) => this.toast.error(extractApiError(err)),
    });
  }

  private saveOrder(list: ImagenAdmin[], principalId: number | null): void {
    if (this.perfumeId == null) {
      return;
    }
    this.savingOrder.set(true);
    this.perfumes
      .reorderImagenes(this.perfumeId, {
        imagenIds: list.map((item) => item.id),
        principalId,
      })
      .subscribe({
        next: (ordenadas) => {
          this.imagenes.set(ordenadas);
          this.savingOrder.set(false);
        },
        error: (err: unknown) => {
          this.savingOrder.set(false);
          this.toast.error(
            extractApiError(err, 'No se pudo actualizar el orden de las fotos.'),
          );
          this.loadImagenes();
        },
      });
  }

  private loadPerfume(): void {
    if (this.perfumeId == null) {
      return;
    }
    this.loadingPerfume.set(true);
    this.perfumes.get(this.perfumeId).subscribe({
      next: (perfume) => {
        this.perfume.set(perfume);
        this.loadingPerfume.set(false);
      },
      error: (err: unknown) => {
        this.loadingPerfume.set(false);
        this.toast.error(
          extractApiError(err, 'No se pudo cargar el perfume.'),
        );
      },
    });
  }

  private loadImagenes(): void {
    if (this.perfumeId == null) {
      return;
    }
    this.loading.set(true);
    this.error.set(null);
    this.perfumes.imagenes(this.perfumeId).subscribe({
      next: (imagenes) => {
        this.imagenes.set(imagenes);
        this.loading.set(false);
      },
      error: (err: unknown) => {
        this.error.set(extractApiError(err, 'No se pudieron cargar las fotos.'));
        this.loading.set(false);
      },
    });
  }

  private tipoPermitido(file: File): boolean {
    if (file.type && TIPOS_PERMITIDOS.has(file.type.toLowerCase())) {
      return true;
    }
    // Fallback por extensión cuando el navegador no informa el content-type.
    const nombre = file.name.toLowerCase();
    const punto = nombre.lastIndexOf('.');
    return (
      punto >= 0 && EXTENSIONES_PERMITIDAS.has(nombre.slice(punto + 1))
    );
  }
}
