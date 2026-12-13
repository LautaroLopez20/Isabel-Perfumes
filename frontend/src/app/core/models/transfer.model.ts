/** Estado de una fila en la vista previa (ImportRowStatus del backend). */
export type ImportRowEstado = 'CREAR' | 'ACTUALIZAR' | 'ERROR';

/**
 * Datos clave de la fila, ya normalizados (ImportRowData del backend).
 * Un campo en null significa que vino inválido: el motivo está en `mensaje`.
 */
export interface ImportRowData {
  nombre: string | null;
  marca: string | null;
  presentacionMl: number | null;
  /** Precio en ARS (BigDecimal serializado como número). */
  precio: number | null;
  stock: number | null;
  familia: string | null;
}

/** Fila devuelta por POST /api/admin/import/preview (ImportRowResponse). */
export interface ImportRow {
  /** En CSV es la fila física (la cabecera es la 1); en JSON, la posición. */
  fila: number;
  estado: ImportRowEstado;
  mensaje: string;
  datos: ImportRowData;
}

/** Error de fila reportado por POST /api/admin/import/commit (ImportError). */
export interface ImportRowError {
  fila: number;
  mensaje: string;
}

/** Resumen de POST /api/admin/import/commit. */
export interface ImportCommitResponse {
  creados: number;
  actualizados: number;
  errores: ImportRowError[];
}

/** Formatos aceptados por GET /api/admin/export. */
export type ExportFormat = 'json' | 'csv';

/** Archivo devuelto por el export: blob + nombre sugerido por el servidor. */
export interface ExportedFile {
  blob: Blob;
  filename: string;
}
