/** Enum del backend: Genero (HOMBRE / MUJER / UNISEX). */
export type Genero = 'HOMBRE' | 'MUJER' | 'UNISEX';

/** Enum del backend: Concentracion (EDT / EDP / PARFUM), opcional. */
export type Concentracion = 'EDT' | 'EDP' | 'PARFUM';

/** Filtro de stock del admin: DISPONIBLE (stock > 0) o AGOTADO (stock = 0). */
export type StockFilter = 'DISPONIBLE' | 'AGOTADO';

/**
 * Perfume devuelto por GET/POST/PUT /api/admin/perfumes y por los PATCH de
 * stock y etiquetas (PerfumeResponse del backend).
 */
export interface PerfumeAdmin {
  id: number;
  nombre: string;
  marca: string;
  replica: boolean;
  descripcion: string | null;
  familiaId: number;
  familiaNombre: string;
  genero: Genero;
  presentacionMl: number;
  concentracion: Concentracion | null;
  /** Precio en ARS (BigDecimal serializado como número). */
  precio: number;
  /** Oferta derivada de precio_oferta; null cuando no hay oferta. */
  precioOferta: number | null;
  stock: number;
  destacado: boolean;
  nuevo: boolean;
  piramideOlfativa: string | null;
  conFoto: boolean;
  createdAt: string;
  updatedAt: string;
}

/** Filtros de GET /api/admin/perfumes. */
export interface PerfumeListFilters {
  search?: string;
  familiaId?: number | null;
  genero?: Genero | null;
  stock?: StockFilter | null;
  conFoto?: boolean | null;
  page?: number;
  size?: number;
}

/** Cuerpo de PATCH /api/admin/perfumes/{id}/etiquetas (null = sin cambios). */
export interface EtiquetaChanges {
  destacado?: boolean;
  nuevo?: boolean;
}

/**
 * Cuerpo de POST /api/admin/perfumes y PUT /api/admin/perfumes/{id}
 * (PerfumeCreateRequest / PerfumeUpdateRequest del backend).
 * Los importes viajan como número (BigDecimal en ARS).
 */
export interface PerfumeRequest {
  nombre: string;
  marca: string;
  replica: boolean;
  /** null cuando no hay descripción. */
  descripcion: string | null;
  familiaId: number;
  genero: Genero;
  presentacionMl: number;
  /** null cuando no aplica (EDT / EDP / PARFUM). */
  concentracion: Concentracion | null;
  precio: number;
  /** Debe ser menor a `precio` cuando existe; null cuando no hay oferta. */
  precioOferta: number | null;
  stock: number;
  destacado: boolean;
  nuevo: boolean;
  /** null cuando está vacío. */
  piramideOlfativa: string | null;
}
