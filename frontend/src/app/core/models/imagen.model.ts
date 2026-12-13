/**
 * Imagen devuelta por GET/POST/PUT de imágenes del panel
 * (ImagenResponse del backend).
 */
export interface ImagenAdmin {
  id: number;
  url: string;
  orden: number;
  principal: boolean;
}

/**
 * Cuerpo de PUT /api/admin/perfumes/{id}/imagenes/orden.
 * `imagenIds` trae todas las imágenes del perfume en el nuevo orden;
 * `principalId` es la imagen principal (o null para mantener la actual).
 */
export interface ImagenOrdenRequest {
  imagenIds: number[];
  principalId: number | null;
}
