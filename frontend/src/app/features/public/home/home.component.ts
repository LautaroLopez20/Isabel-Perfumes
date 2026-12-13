import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Observable, catchError, of, Subject } from 'rxjs';
import { takeUntil } from 'rxjs/operators';
import { PublicConfig, PublicPerfume } from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { instagramLink, whatsappLink } from '../../../core/utils/contact.util';
import { PerfumeCardComponent } from '../components/perfume-card/perfume-card.component';

/**
 * Inicio: hero con textos editables (con fallbacks elegantes), hasta 8
 * destacados en grilla, bloque "Sobre Isabel Perfumes" (oculto si está
 * vacío) y CTA a WhatsApp/Instagram solo si están configurados.
 */
@Component({
  selector: 'app-home',
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, PerfumeCardComponent],
})
export class HomeComponent {
  private readonly catalog = inject(PublicCatalogService);
  private readonly destroy$ = new Subject<void>();

  private readonly config$: Observable<PublicConfig | null> = this.catalog
    .config()
    .pipe(catchError(() => of(null)));

  readonly config = toSignal(this.config$, { initialValue: null });

  /** Estados: null=cargando, 'error'=error de red, []=vacío sin error. */
  private readonly destacadosSubject = new Subject<PublicPerfume[] | null>();
  readonly destacados = toSignal(this.destacadosSubject, { initialValue: null });
  readonly hasError = signal(false);

  readonly heroTitulo = computed(
    () =>
      this.config()?.heroTitulo?.trim() || 'Perfumes que dejan huella',
  );
  readonly heroSubtitulo = computed(
    () =>
      this.config()?.heroSubtitulo?.trim() ||
      'Réplicas y originales con retiro en persona.',
  );
  readonly sobreTexto = computed(
    () => this.config()?.sobreTexto?.trim() || '',
  );
  readonly waLink = computed(() => whatsappLink(this.config()?.whatsapp ?? ''));
  readonly igLink = computed(() =>
    instagramLink(this.config()?.instagram ?? ''),
  );

  loadDestacados(): void {
    this.catalog
      .destacados()
      .pipe(takeUntil(this.destroy$))
      .subscribe({
        next: (perfumes) => {
          this.hasError.set(false);
          this.destacadosSubject.next(perfumes);
        },
        error: () => {
          this.hasError.set(true);
          this.destacadosSubject.next(null);
        },
      });
  }

  ngOnInit(): void {
    this.loadDestacados();
  }

  onRetry(): void {
    this.loadDestacados();
  }

  ngOnDestroy(): void {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
