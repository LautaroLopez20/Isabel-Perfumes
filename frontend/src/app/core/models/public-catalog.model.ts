import { Concentracion, Genero } from './perfume.model';

/**
 * Configuración visible en el sitio público (GET /api/public/config).
 * El backend devuelve cadena vacía (nunca null) cuando un campo no tiene
 * valor cargado; el front trata "" y ausencia de config igual: oculto.
 */
export interface PublicConfig {
  whatsapp: string;
  instagram: string;
  direccion: string;
  horarios: string;
  textoRetiro: string;
  heroTitulo: string;
  heroSubtitulo: string;
  sobreTexto: string;
}

/** Familia olfativa referenciada por un perfume público (FamiliaRef). */
export interface PublicFamiliaRef {
  id: number;
  nombre: string;
}

/**
 * Imagen de la galería pública (ImagenRef del backend): solo url y si es
 * la principal. Las imágenes ya vienen ordenadas.
 */
export interface PublicImagen {
  url: string;
  principal: boolean;
}

/**
 * Perfume tal como lo ve el visitante (PublicPerfumeResponse del backend).
 * Nunca expone el stock numérico: solo el booleano `disponible`
 * (stock > 0), que es lo que decide si hay botón de contacto.
 * `precioOferta != null` ⇒ hay oferta (no existe booleano `oferta`).
 * Fechas en ISO-8601.
 */
export interface PublicPerfume {
  id: number;
  nombre: string;
  marca: string;
  replica: boolean;
  descripcion: string | null;
  /** El backend siempre lo envía; se tipa nullable por seguridad. */
  familia: PublicFamiliaRef | null;
  genero: Genero;
  presentacionMl: number;
  concentracion: Concentracion | null;
  /** Precio en ARS (BigDecimal serializado como número). */
  precio: number;
  precioOferta: number | null;
  disponible: boolean;
  destacado: boolean;
  nuevo: boolean;
  piramideOlfativa: string | null;
  imagenes: PublicImagen[];
  createdAt: string;
}

/** Filtros de GET /api/public/perfumes (todos opcionales). */
export interface PublicCatalogFilters {
  search?: string | null;
  familiaId?: number | null;
  genero?: Genero | null;
  marca?: string | null;
  /** Desactivado por defecto: solo se envía cuando es true. */
  disponible?: boolean;
  oferta?: boolean;
  replica?: boolean;
}
