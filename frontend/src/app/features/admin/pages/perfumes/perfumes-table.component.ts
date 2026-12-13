import {
  Component,
  DestroyRef,
  OnInit,
  computed,
  inject,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subject, debounceTime, distinctUntilChanged } from 'rxjs';
import { PrimeTemplate } from 'primeng/api';
import { TableModule } from 'primeng/table';
import { Familia } from '../../../../core/models/familia.model';
import {
  EtiquetaChanges,
  Genero,
  PerfumeAdmin,
  PerfumeListFilters,
  StockFilter,
} from '../../../../core/models/perfume.model';
import { FamiliaAdminService } from '../../../../core/services/familia-admin.service';
import { PerfumeAdminService } from '../../../../core/services/perfume-admin.service';
import {
  formatArs,
  generoLabel,
} from '../../../../core/utils/format.util';
import { extractApiError } from '../../../../core/utils/http-error.util';
import { ConfirmService } from '../../../../shared/services/confirm.service';
import { ToastService } from '../../../../shared/services/toast.service';

/**
 * Tabla de perfumes del panel: búsqueda, filtros, paginación server-side,
 * stock inline, toggles de etiquetas y borrado con confirmación.
 */
@Component({
  selector: 'app-admin-perfumes',
  templateUrl: './perfumes-table.component.html',
  styleUrl: './perfumes-table.component.scss',
  imports: [FormsModule, RouterLink, TableModule, PrimeTemplate],
})
export class PerfumesTableComponent implements OnInit {
  private readonly perfumes = inject(PerfumeAdminService);
  private readonly familiasApi = inject(FamiliaAdminService);
  private readonly toast = inject(ToastService);
  private readonly confirm = inject(ConfirmService);
  private readonly destroyRef = inject(DestroyRef);
  private loadCounter = 0;

  // Datos y paginación
  readonly rows = signal<PerfumeAdmin[]>([]);
  readonly total = signal(0);
  readonly page = signal(0);
  readonly pageSize = 10;
  readonly loading = signal(false);
  readonly error = signal<string | null>(null);
  // Tokens de actualización pendientes por ID de perfume para descartar
  // respuestas viejas cuando lleguen actualizaciones posteriores.
  private pendingTokens = new Map<number, number>();

  // Filtros
  readonly search = signal('');
  readonly familiaId = signal<number | null>(null);
  readonly genero = signal<Genero | null>(null);
  readonly stock = signal<StockFilter | null>(null);
  readonly conFoto = signal<boolean | null>(null);
  readonly familias = signal<Familia[]>([]);

  readonly generoOptions: { label: string; value: Genero | null }[] = [
    { label: 'Todos los géneros', value: null },
    { label: 'Hombre', value: 'HOMBRE' },
    { label: 'Mujer', value: 'MUJER' },
    { label: 'Unisex', value: 'UNISEX' },
  ];
  readonly stockOptions: { label: string; value: StockFilter | null }[] = [
    { label: 'Todo el stock', value: null },
    { label: 'Disponible', value: 'DISPONIBLE' },
    { label: 'Agotado', value: 'AGOTADO' },
  ];
  readonly fotoOptions: { label: string; value: boolean | null }[] = [
    { label: 'Con o sin foto', value: null },
    { label: 'Con foto', value: true },
    { label: 'Sin foto', value: false },
  ];

  // Helpers para la plantilla
  readonly formatArs = formatArs;
  readonly generoLabel = generoLabel;

  readonly totalPages = computed(() =>
    Math.max(1, Math.ceil(this.total() / this.pageSize)),
  );
  readonly pageLabel = computed(
    () => `Página ${this.page() + 1} de ${this.totalPages()}`,
  );
  readonly rangeLabel = computed(() => {
    const totalItems = this.total();
    if (totalItems === 0) {
      return 'Sin resultados';
    }
    const from = this.page() * this.pageSize + 1;
    const to = Math.min(totalItems, (this.page() + 1) * this.pageSize);
    return `Mostrando ${from}–${to} de ${totalItems}`;
  });
  readonly hasActiveFilters = computed(
    () =>
      this.search().trim() !== '' ||
      this.familiaId() !== null ||
      this.genero() !== null ||
      this.stock() !== null ||
      this.conFoto() !== null,
  );

  private readonly searchInput$ = new Subject<string>();

  constructor() {
    this.searchInput$
      .pipe(
        debounceTime(300),
        distinctUntilChanged(),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((value) => {
        // Si el valor ya quedó sincronizado (p. ej. "Limpiar filtros"),
        // no hace falta recargar de nuevo.
        if (value === this.search()) {
          return;
        }
        this.search.set(value);
        this.reload();
      });
  }

  ngOnInit(): void {
    this.loadFamilias();
    this.load();
  }

  load(): void {
    const currentId = this.loadCounter++;
    this.loading.set(true);
    this.error.set(null);
    // Limpiamos tokens de actualización pendientes al recargar la tabla.
    this.pendingTokens.clear();
    const filters: PerfumeListFilters = {
      search: this.search() || undefined,
      familiaId: this.familiaId(),
      genero: this.genero(),
      stock: this.stock(),
      conFoto: this.conFoto(),
      page: this.page(),
      size: this.pageSize,
    };
    this.perfumes.list(filters).subscribe({
      next: (result) => {
        if (currentId === this.loadCounter - 1) {
          this.rows.set(result.content);
          this.total.set(result.totalElements);
          this.loading.set(false);
        }
      },
      error: (err: unknown) => {
        if (currentId === this.loadCounter - 1) {
          this.error.set(extractApiError(err));
          this.loading.set(false);
        }
      },
    });
  }

  reload(): void {
    this.page.set(0);
    this.load();
  }

  // Filtros
  onSearchInput(event: Event): void {
    const target = event.target as HTMLInputElement;
    this.searchInput$.next(target.value);
  }

  onFamiliaChange(value: number | null): void {
    this.familiaId.set(value);
    this.reload();
  }

  onGeneroChange(value: Genero | null): void {
    this.genero.set(value);
    this.reload();
  }

  onStockFilterChange(value: StockFilter | null): void {
    this.stock.set(value);
    this.reload();
  }

  onFotoChange(value: boolean | null): void {
    this.conFoto.set(value);
    this.reload();
  }

  clearFilters(): void {
    this.searchInput$.next('');
    this.search.set('');
    this.familiaId.set(null);
    this.genero.set(null);
    this.stock.set(null);
    this.conFoto.set(null);
    this.reload();
  }

  // Paginación
  prevPage(): void {
    if (this.page() > 0) {
      this.page.update((p) => p - 1);
      this.load();
    }
  }

  nextPage(): void {
    if (this.page() + 1 < this.totalPages()) {
      this.page.update((p) => p + 1);
      this.load();
    }
  }

  // Stock inline
  onStockChangeForRow(perfume: PerfumeAdmin, event: Event): void {
    const input = event.target as HTMLInputElement;
    const raw = input.value.trim();
    const parsed = Number(raw);

    if (raw === '' || !Number.isInteger(parsed) || parsed < 0) {
      this.toast.error('El stock debe ser un número entero mayor o igual a 0.');
      input.value = String(perfume.stock);
      return;
    }
    if (parsed === perfume.stock) {
      input.value = String(perfume.stock);
      return;
    }
    this.saveStock(perfume, parsed);
  }

  private saveStock(perfume: PerfumeAdmin, stock: number): void {
    const token = (this.pendingTokens.get(perfume.id) || 0) + 1;
    this.pendingTokens.set(perfume.id, token);

    const optimistic: PerfumeAdmin = { ...perfume, stock };
    this.replaceRow(optimistic);
    this.perfumes.updateStock(perfume.id, stock).subscribe({
      next: (updated) => {
        const currentToken = this.pendingTokens.get(perfume.id);
        if (currentToken === token) {
          this.replaceRow(updated);
          this.toast.success('Stock actualizado.');
        }
        // Si el token no coincide, la respuesta es antigua; la descartamos.
      },
      error: (err: unknown) => {
        this.replaceRow(perfume);
        this.toast.error(extractApiError(err));
      },
    });
  }

  // Etiquetas
  onTagToggle(
    perfume: PerfumeAdmin,
    tag: 'destacado' | 'nuevo',
    value: boolean,
  ): void {
    const changes: EtiquetaChanges =
      tag === 'destacado' ? { destacado: value } : { nuevo: value };
    const token = (this.pendingTokens.get(perfume.id) || 0) + 1;
    this.pendingTokens.set(perfume.id, token);

    const optimistic: PerfumeAdmin = { ...perfume };
    if (tag === 'destacado') {
      optimistic.destacado = value;
    } else {
      optimistic.nuevo = value;
    }
    this.replaceRow(optimistic);

    this.perfumes.updateEtiquetas(perfume.id, changes).subscribe({
      next: (updated) => {
        const currentToken = this.pendingTokens.get(perfume.id);
        if (currentToken === token) {
          this.replaceRow(updated);
          this.toast.success('Etiqueta actualizada.');
        }
        // Si el token no coincide, la respuesta es antigua; la descartamos.
      },
      error: (err: unknown) => {
        this.replaceRow(perfume);
        this.toast.error(extractApiError(err));
      },
    });
  }

  // Borrado
  async deletePerfume(perfume: PerfumeAdmin): Promise<void> {
    const confirmed = await this.confirm.confirm({
      header: 'Eliminar perfume',
      message: `¿Eliminar "${perfume.nombre}" (${perfume.marca}, ${perfume.presentacionMl} ml)? Esta acción no se puede deshacer.`,
      confirmLabel: 'Eliminar',
      cancelLabel: 'Cancelar',
      danger: true,
    });
    if (!confirmed) {
      return;
    }
    this.perfumes.remove(perfume.id).subscribe({
      next: () => {
        this.toast.success('Perfume eliminado.');
        // Si se vació la última página, volver una atrás.
        if (this.rows().length === 1 && this.page() > 0) {
          this.page.update((p) => p - 1);
        }
        this.load();
      },
      error: (err: unknown) => this.toast.error(extractApiError(err)),
    });
  }

  private loadFamilias(): void {
    this.familiasApi.list().subscribe({
      next: (familias) => this.familias.set(familias),
      error: (err: unknown) =>
        this.toast.error(
          extractApiError(err, 'No se pudieron cargar las familias olfativas.'),
        ),
    });
  }

  private replaceRow(updated: PerfumeAdmin): void {
    this.rows.update((list) =>
      list.map((row) => (row.id === updated.id ? updated : row)),
    );
  }
}
