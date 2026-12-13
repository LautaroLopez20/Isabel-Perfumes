import { ChangeDetectionStrategy, Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, ParamMap, Params, Router } from '@angular/router';
import {
  Subject,
  Subscription,
  catchError,
  debounceTime,
  distinctUntilChanged,
  forkJoin,
  of,
} from 'rxjs';
import { Familia } from '../../../core/models/familia.model';
import { Genero } from '../../../core/models/perfume.model';
import {
  PublicCatalogFilters,
  PublicPerfume,
} from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { generoLabel } from '../../../core/utils/format.util';
import { extractApiError } from '../../../core/utils/http-error.util';
import { PerfumeCardComponent } from '../components/perfume-card/perfume-card.component';

/** Tanda de "Cargar más" (SPEC: 24 en 24). */
const PAGE_SIZE = 24;
/** Debounce del buscador por nombre. */
const SEARCH_DEBOUNCE_MS = 300;
const GENEROS: readonly Genero[] = ['HOMBRE', 'MUJER', 'UNISEX'];

/**
 * Catálogo público: filtros + buscador con grilla y "Cargar más".
 *
 * La URL es la única fuente de verdad de los filtros (compartible y
 * recargable): cualquier cambio de UI navega y la suscripción a
 * queryParamMap hace el fetch, lo que también cubre "atrás"/"adelante".
 * La paginación es acumulativa en memoria: cada "Cargar más" agrega la
 * siguiente tanda de 24; al cambiar un filtro vuelve a la página 0.
 * `disponible` va desactivado por defecto (SPEC, regla 6).
 */
@Component({
  selector: 'app-catalog',
  templateUrl: './catalog.component.html',
  styleUrl: './catalog.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [PerfumeCardComponent],
})
export class CatalogComponent {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly catalog = inject(PublicCatalogService);
  private readonly destroyRef = inject(DestroyRef);

  /** Opciones de los selects de filtro. */
  readonly familias = signal<Familia[]>([]);
  readonly marcas = signal<string[]>([]);
  readonly generos: readonly Genero[] = GENEROS;
  readonly generoLabel = generoLabel;

  /** Filtros vigentes (reflejados también en la URL y en los controles). */
  readonly filters = signal<PublicCatalogFilters>({});

  readonly perfumes = signal<PublicPerfume[]>([]);
  readonly totalElements = signal(0);
  readonly page = signal(0);
  readonly loading = signal(false);
  readonly loadingMore = signal(false);
  readonly error = signal<string | null>(null);

  readonly hasMore = computed(
    () => this.perfumes().length < this.totalElements(),
  );

  private readonly searchInput$ = new Subject<string>();
  private listSub: Subscription | null = null;

  constructor() {
    // Cancela la última petición del listado si se destruye la pantalla.
    this.destroyRef.onDestroy(() => this.listSub?.unsubscribe());

    this.route.queryParamMap
      .pipe(takeUntilDestroyed())
      .subscribe((params) => {
        this.filters.set(this.parseFilters(params));
        this.fetch(0, false);
      });

    this.searchInput$
      .pipe(
        debounceTime(SEARCH_DEBOUNCE_MS),
        distinctUntilChanged(),
        takeUntilDestroyed(),
      )
      .subscribe((value) =>
        this.applyFilters(
          {
            ...this.filters(),
            search: value.trim() || null,
          },
          // El debounce evita un tandeo por tecla; replaceUrl evita llenar
          // el historial con cada consulta escrita.
          true,
        ),
      );

    forkJoin({
      familias: this.catalog.familias(),
      marcas: this.catalog.marcas(),
    })
      .pipe(
        catchError(() =>
          of({ familias: [] as Familia[], marcas: [] as string[] }),
        ),
        takeUntilDestroyed(),
      )
      .subscribe(({ familias, marcas }) => {
        this.familias.set(familias);
        this.marcas.set(marcas);
      });
  }

  // Filtros → URL

  onSearchInput(event: Event): void {
    this.searchInput$.next((event.target as HTMLInputElement).value);
  }

  onFamiliaChange(event: Event): void {
    const raw = (event.target as HTMLSelectElement).value;
    this.applyFilters({
      ...this.filters(),
      familiaId: raw ? Number(raw) : null,
    });
  }

  onGeneroChange(event: Event): void {
    const raw = (event.target as HTMLSelectElement).value;
    this.applyFilters({
      ...this.filters(),
      genero: raw ? (raw as Genero) : null,
    });
  }

  onMarcaChange(event: Event): void {
    const raw = (event.target as HTMLSelectElement).value;
    this.applyFilters({ ...this.filters(), marca: raw || null });
  }

  onDisponibleChange(event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.applyFilters({ ...this.filters(), disponible: checked });
  }

  onOfertaChange(event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.applyFilters({ ...this.filters(), oferta: checked });
  }

  onReplicaChange(event: Event): void {
    const checked = (event.target as HTMLInputElement).checked;
    this.applyFilters({ ...this.filters(), replica: checked });
  }

  clearFilters(): void {
    // Vacía el buffer del debounce para que una búsqueda pendiente no se
    // reaplique después de limpiar.
    this.searchInput$.next('');
    this.applyFilters({});
  }

  // Listado

  loadMore(): void {
    if (this.loading() || this.loadingMore()) {
      return;
    }
    this.fetch(this.page() + 1, true);
  }

  /** Reintenta lo que falló: página 0 si la lista está vacía, si no la tanda. */
  retry(): void {
    if (this.perfumes().length === 0) {
      this.fetch(0, false);
    } else {
      this.fetch(this.page() + 1, true);
    }
  }

  // Internos

  /**
   * Escribe el estado completo deseado en la query string (sin merge: los
   * filtros vacíos se eliminan de la URL). El buscador usa replaceUrl para
   * no llenar el historial con cada tecla.
   */
  private applyFilters(
    filters: PublicCatalogFilters,
    replaceUrl = false,
  ): void {
    this.filters.set(filters);

    const queryParams: Params = {};
    const search = filters.search?.trim();
    if (search) {
      queryParams['search'] = search;
    }
    if (filters.familiaId != null) {
      queryParams['familiaId'] = String(filters.familiaId);
    }
    if (filters.genero) {
      queryParams['genero'] = filters.genero;
    }
    const marca = filters.marca?.trim();
    if (marca) {
      queryParams['marca'] = marca;
    }
    if (filters.disponible) {
      queryParams['disponible'] = 'true';
    }
    if (filters.oferta) {
      queryParams['oferta'] = 'true';
    }
    if (filters.replica) {
      queryParams['replica'] = 'true';
    }

    void this.router.navigate(['/catalogo'], { queryParams, replaceUrl });
  }

  private parseFilters(params: ParamMap): PublicCatalogFilters {
    const filters: PublicCatalogFilters = {};

    const search = params.get('search')?.trim();
    if (search) {
      filters.search = search;
    }
    const familiaId = params.get('familiaId');
    if (familiaId && Number.isFinite(Number(familiaId))) {
      filters.familiaId = Number(familiaId);
    }
    const genero = params.get('genero');
    if (genero && (GENEROS as readonly string[]).includes(genero)) {
      filters.genero = genero as Genero;
    }
    const marca = params.get('marca')?.trim();
    if (marca) {
      filters.marca = marca;
    }
    if (params.get('disponible') === 'true') {
      filters.disponible = true;
    }
    if (params.get('oferta') === 'true') {
      filters.oferta = true;
    }
    if (params.get('replica') === 'true') {
      filters.replica = true;
    }
    return filters;
  }

  /**
   * Única vía de carga. Cada petición cancela a la anterior (unsubscribe
   * del HttpClient). En reset limpia la lista para no mostrar resultados
   * viejos ni permitir "Cargar más" mientras cambian los filtros.
   */
  private fetch(page: number, append: boolean): void {
    this.listSub?.unsubscribe();
    this.loading.set(false);
    this.loadingMore.set(false);

    if (append) {
      this.loadingMore.set(true);
    } else {
      this.perfumes.set([]);
      this.totalElements.set(0);
      this.page.set(0);
      this.loading.set(true);
      this.error.set(null);
    }

    this.listSub = this.catalog
      .list(this.filters(), page, PAGE_SIZE)
      .subscribe({
        next: (result) => {
          this.perfumes.set(
            append ? [...this.perfumes(), ...result.content] : result.content,
          );
          this.totalElements.set(result.totalElements);
          this.page.set(result.page);
          this.loading.set(false);
          this.loadingMore.set(false);
          this.error.set(null);
        },
        error: (err: unknown) => {
          this.loading.set(false);
          this.loadingMore.set(false);
          if (!append) {
            this.perfumes.set([]);
            this.totalElements.set(0);
          }
          this.error.set(
            extractApiError(err, 'No pudimos cargar el catálogo.'),
          );
        },
      });
  }
}
