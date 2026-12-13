/**
 * Configuración global del sitio (GET /api/admin/configuracion).
 * null = el campo todavía no tiene valor cargado.
 */
export interface Configuracion {
  whatsapp: string | null;
  instagram: string | null;
  direccion: string | null;
  horarios: string | null;
  textoRetiro: string | null;
  heroTitulo: string | null;
  heroSubtitulo: string | null;
  sobreTexto: string | null;
}

/**
 * Cuerpo de PUT /api/admin/configuracion. El backend hace merge:
 * `null` no modifica el valor y `""` lo limpia.
 */
export type ConfiguracionUpdate = Partial<Configuracion>;
