/** Usuario autenticado devuelto por /api/auth/login y /api/auth/me. */
export interface SessionUser {
  username: string;
}

/** Cuerpo de PUT /api/auth/password (cambio de contraseña). */
export interface PasswordChangeRequest {
  currentPassword: string;
  /** Mínimo 8 caracteres (validado también en el backend). */
  newPassword: string;
}

/** Respuesta de PUT /api/auth/password. */
export interface PasswordChangeResponse {
  username: string;
}
