import { Concentracion, Genero } from '../models/perfume.model';

const arsFormatter = new Intl.NumberFormat('es-AR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

/** Precio en ARS con formato $15.000 (es-AR). */
export function formatArs(value: number): string {
  return `$${arsFormatter.format(value)}`;
}

/** "HOMBRE" -> "Hombre". */
export function generoLabel(genero: Genero): string {
  const lower = genero.toLowerCase();
  return lower.charAt(0).toUpperCase() + lower.slice(1);
}

/** "EDT" -> "EDT"; null -> "". */
export function concentracionLabel(concentracion: Concentracion | null): string {
  return concentracion ?? '';
}
