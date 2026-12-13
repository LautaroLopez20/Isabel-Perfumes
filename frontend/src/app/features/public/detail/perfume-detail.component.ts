import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { HttpErrorResponse } from '@angular/common/http';
import { ActivatedRoute, ParamMap, RouterLink } from '@angular/router';
import { Observable, Subscription, catchError, of } from 'rxjs';
import {
  PublicConfig,
  PublicImagen,
  PublicPerfume,
} from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { extractApiError } from '../../../core/utils/http-error.util';
import {
  concentracionLabel,
  formatArs,
  generoLabel,
} from '../../../core/utils/format.util';
import { instagramLink, whatsappLink } from '../../../core/utils/contact.util';

/** Máximo de miniaturas en la galería (invariante: máximo 5 imágenes por perfume). */
const MAX_GALERIA_IMAGENES = 5;

type DetailState = 'loading' | 'perfume' | 'not-found' | 'error';

/** Una sola etiqueta con prioridad Oferta > Nuevo > Destacado (misma regla que la card). */
interface DetalleBadge {
  label: string;
  cls: string;
}

/**
 * Ficha de una presentación (ruta /perfume/:id).
 *
 * Reglas de dominio que respeta:
 * - Cada presentación es un registro independiente: la ficha se carga por id.
 * - stock = 0 ⇒ "Agotado" y sin botón de contacto (WhatsApp/Instagram).
 * - La oferta deriva de `precioOferta`: el precio regular se tacha y se
 *   muestra el de oferta.
 * - "Réplica" es discreto y solo en la ficha; además un badge con prioridad
 *   Oferta > Nuevo > Destacado (una sola).
 */
@Component({
  selector: 'app-perfume-detail',
  templateUrl: './perfume-detail.component.html',
  styleUrl: './perfume-detail.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
})
export class PerfumeDetailComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly catalog = inject(PublicCatalogService);
  private readonly destroyRef = inject(DestroyRef);

  /** Estado de la ficha: loading | perfume | not-found | error. */
  readonly state = signal<DetailState>('loading');
  readonly perfume = signal<PublicPerfume | null>(null);
  readonly errorMessage = signal<string | null>(null);

  /** Id actual (para el reintento). */
  private currentId: number | null = null;

  /** Última petición del detalle; se cancela al cambiar de id o recargar. */
  private loadSub: Subscription | null = null;

  private readonly selectedImageIndex = signal<number | null>(null);

  // Configuración del sitio (contacto) y derivados de contacto.
  private readonly config$: Observable<PublicConfig | null> = this.catalog
    .config()
    .pipe(catchError(() => of(null)));

  readonly config = toSignal(this.config$, { initialValue: null });

  readonly waLink = computed(() => whatsappLink(this.config()?.whatsapp ?? ''));
  readonly igLink = computed(() => instagramLink(this.config()?.instagram ?? ''));

  // Helpers de formato expuestos para el template.
  readonly generoLabel = generoLabel;
  readonly concentracionLabel = concentracionLabel;

  // Galería: cada imagen es un registro independiente; la principal es la
  // que tiene principal=true (o la primera). Miniaturas: hasta MAX_GALERIA_IMAGENES.
  readonly imagenes = computed<PublicImagen[]>(
    () => this.perfume()?.imagenes ?? [],
  );
  readonly thumbnails = computed<PublicImagen[]>(() =>
    this.imagenes().slice(0, MAX_GALERIA_IMAGENES),
  );
  readonly imagenPrincipal = computed<PublicImagen | null>(() => {
    const imagenes = this.imagenes();
    return imagenes.find((imagen) => imagen.principal) ?? imagenes[0] ?? null;
  });
  readonly selectedImagen = computed<PublicImagen | null>(() => {
    const imagenes = this.imagenes();
    if (imagenes.length === 0) {
      return null;
    }
    const index = this.selectedImageIndex();
    if (index != null && index >= 0 && index < imagenes.length) {
      return imagenes[index];
    }
    return this.imagenPrincipal();
  });
  /** Alt de la imagen grande: describe la miniatura seleccionada, no siempre la principal. */
  readonly mainImageAlt = computed(() => {
    const index = this.selectedImageIndex();
    if (index != null && index >= 0 && index < (this.perfume()?.imagenes?.length ?? 0)) {
      return `Foto ${index + 1} de ${this.perfume()?.nombre ?? 'Isabel Perfumes'}`;
    }
    return this.principalAlt();
  });

  // Etiqueta única con prioridad Oferta > Nuevo > Destacado.
  readonly badge = computed<DetalleBadge | null>(() => {
    const perfume = this.perfume();
    if (!perfume) {
      return null;
    }
    if (perfume.precioOferta != null) {
      return { label: 'Oferta', cls: 'oferta' };
    }
    if (perfume.nuevo) {
      return { label: 'Nuevo', cls: 'nuevo' };
    }
    if (perfume.destacado) {
      return { label: 'Destacado', cls: 'destacado' };
    }
    return null;
  });

  // Precios: la oferta (si existe) es la vigente; el original se tacha.
  readonly precioVisible = computed(() => {
    const perfume = this.perfume();
    if (!perfume) {
      return '';
    }
    return formatArs(perfume.precioOferta ?? perfume.precio);
  });
  readonly precioRegular = computed(() => {
    const perfume = this.perfume();
    if (!perfume) {
      return '';
    }
    return formatArs(perfume.precio);
  });

  // Estado de stock: 'Disponible' | 'Agotado' (sin mostrar unidades).
  readonly estado = computed(() => {
    const perfume = this.perfume();
    if (!perfume) {
      return '';
    }
    return perfume.disponible ? 'Disponible' : 'Agotado';
  });

  // WhatsApp con mensaje prearmado (nombre, marca, presentación, precio vigente).
  readonly whatsappMessage = computed(() => {
    const perfume = this.perfume();
    if (!perfume) {
      return '';
    }
    const precio = formatArs(perfume.precioOferta ?? perfume.precio);
    return `Hola, quiero consultar "${perfume.nombre}" de ${perfume.marca}. Presentación: ${perfume.presentacionMl} ml. Precio: ${precio}.`;
  });

  /** Link de WhatsApp con el mensaje prearmado; null si no hay config o está agotado. */
  readonly waHref = computed<string | null>(() => {
    const perfume = this.perfume();
    if (!perfume || !perfume.disponible) {
      return null;
    }
    const base = this.waLink();
    if (!base) {
      return null;
    }
    const message = this.whatsappMessage();
    if (!message) {
      return null;
    }
    return `${base}${base.includes('?') ? '&' : '?'}text=${encodeURIComponent(message)}`;
  });

  constructor() {
    this.route.paramMap
      .pipe(takeUntilDestroyed())
      .subscribe((params: ParamMap) => {
        this.loadFromParams(params);
      });

    // Cancela la petición del detalle si el componente se destruye.
    this.destroyRef.onDestroy(() => {
      this.loadSub?.unsubscribe();
    });
  }

  // Métodos de plantilla

  selectImageIndex(index: number): void {
    this.selectedImageIndex.set(index);
  }

  miniAlt(index: number): string {
    const nombre = this.perfume()?.nombre ?? 'Isabel Perfumes';
    return `Foto ${index + 1} de ${nombre}`;
  }

  principalAlt(): string {
    const nombre = this.perfume()?.nombre ?? 'Isabel Perfumes';
    return `Foto de ${nombre}`;
  }

  /** Reintenta la ficha del id actual (404/error incluidos). */
  retry(): void {
    if (this.currentId != null) {
      this.load(this.currentId);
    }
  }

  // Internos

  private loadFromParams(params: ParamMap): void {
    const raw = params.get('id');
    if (raw == null || !/^\d+$/.test(raw)) {
      this.state.set('not-found');
      return;
    }
    this.load(Number(raw));
  }

  /**
   * Única vía de carga. Cada petición cancela a la anterior (unsubscribe
   * del HttpClient), así que cambiar de id no deja peticiones viejas.
   */
  private load(id: number): void {
    this.currentId = id;

    this.loadSub?.unsubscribe();
    this.loadSub = null;

    this.state.set('loading');
    this.perfume.set(null);
    this.errorMessage.set(null);
    this.selectedImageIndex.set(null);

    this.loadSub = this.catalog.get(id).subscribe({
      next: (perfume: PublicPerfume) => {
        this.state.set('perfume');
        this.perfume.set(perfume);
      },
      error: (err: unknown) => {
        if (err instanceof HttpErrorResponse && err.status === 404) {
          this.state.set('not-found');
          return;
        }
        this.state.set('error');
        this.errorMessage.set(
          extractApiError(err, 'No pudimos cargar la ficha.'),
        );
      },
    });
  }
}
