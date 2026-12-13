import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Observable, catchError, of } from 'rxjs';
import { PublicConfig } from '../../../core/models/public-catalog.model';
import { PublicCatalogService } from '../../../core/services/public-catalog.service';
import { instagramLink, whatsappLink } from '../../../core/utils/contact.util';

/**
 * Shell del sitio público: header editorial con wordmark y navegación
 * (Inicio, Catálogo) con menú mobile, main con el router-outlet y footer
 * con el contacto desde la config pública. Lo que esté vacío se oculta.
 */
@Component({
  selector: 'app-public-layout',
  templateUrl: './public-layout.component.html',
  styleUrl: './public-layout.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
})
export class PublicLayoutComponent {
  private readonly catalog = inject(PublicCatalogService);

  /** null = aún sin cargar o sin respuesta: el footer degrada en silencio. */
  private readonly config$: Observable<PublicConfig | null> = this.catalog
    .config()
    .pipe(catchError(() => of(null)));

  readonly config = toSignal(this.config$, { initialValue: null });

  readonly menuOpen = signal(false);
  readonly anio = new Date().getFullYear();

  readonly waLink = computed(() => whatsappLink(this.config()?.whatsapp ?? ''));
  readonly igLink = computed(() =>
    instagramLink(this.config()?.instagram ?? ''),
  );
  readonly whatsappLabel = computed(() =>
    (this.config()?.whatsapp ?? '').trim(),
  );
  readonly instagramLabel = computed(() => {
    const handle = (this.config()?.instagram ?? '').trim().replace(/^@+/, '');
    return handle ? `@${handle}` : '';
  });
  readonly direccion = computed(() =>
    (this.config()?.direccion ?? '').trim(),
  );
  readonly horarios = computed(() => (this.config()?.horarios ?? '').trim());
  readonly textoRetiro = computed(() =>
    (this.config()?.textoRetiro ?? '').trim(),
  );

  readonly hasContact = computed(
    () =>
      !!this.waLink() ||
      !!this.igLink() ||
      !!this.direccion() ||
      !!this.horarios(),
  );

  toggleMenu(): void {
    this.menuOpen.update((open) => !open);
  }
}
