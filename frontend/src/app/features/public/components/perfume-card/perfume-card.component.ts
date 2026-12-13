import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { PublicPerfume } from '../../../../core/models/public-catalog.model';
import { formatArs } from '../../../../core/utils/format.util';

/**
 * Card reutilizable del catálogo público (home y catálogo).
 *
 * Reglas de dominio que respeta:
 * - Precio en ARS con formato $15.000; si hay oferta se tacha el original
 *   y se muestra el de oferta (la oferta deriva de `precioOferta`).
 * - Un solo badge por card con prioridad Oferta > Nuevo > Destacado.
 * - stock = 0 ⇒ overlay "Agotado"; nunca hay botón de contacto acá.
 * - "Réplica" es discreto y solo en la ficha: no aparece en la card.
 *
 * La card es el enlace a la ficha: navega a /perfume/:id.
 */
@Component({
  selector: 'app-perfume-card',
  templateUrl: './perfume-card.component.html',
  styleUrl: './perfume-card.component.scss',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
})
export class PerfumeCardComponent {
  readonly perfume = input.required<PublicPerfume>();

  /** Imagen principal; si no hay fotos, placeholder tipográfico. */
  readonly imagenPrincipal = computed(() => {
    const imagenes = this.perfume().imagenes ?? [];
    return (
      imagenes.find((imagen) => imagen.principal)?.url ??
      imagenes[0]?.url ??
      null
    );
  });

  readonly enOferta = computed(() => this.perfume().precioOferta != null);

  /** Prioridad de badges en card: Oferta > Nuevo > Destacado (una sola). */
  readonly badge = computed<{ label: string; cls: string } | null>(() => {
    const perfume = this.perfume();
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

  /** Precio vigente: el de oferta si existe, si no el regular. */
  readonly precioVisible = computed(() =>
    formatArs(this.perfume().precioOferta ?? this.perfume().precio),
  );

  readonly precioRegular = computed(() => formatArs(this.perfume().precio));

  readonly alt = computed(
    () => `${this.perfume().nombre} — ${this.perfume().marca}`,
  );
}
