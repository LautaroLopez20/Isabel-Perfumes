/** Familia olfativa (GET /api/admin/familias). */
export interface Familia {
  id: number;
  nombre: string;
}

/** Cuerpo de POST /api/admin/familias y PUT /api/admin/familias/{id}. */
export interface FamiliaRequest {
  nombre: string;
}
