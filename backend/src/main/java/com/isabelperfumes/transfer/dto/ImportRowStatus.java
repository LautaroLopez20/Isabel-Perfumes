package com.isabelperfumes.transfer.dto;

/**
 * Estado de una fila durante la importación.
 * Los valores son los que viajan en la API (es-AR).
 */
public enum ImportRowStatus {
    /** La fila es válida y no coincide con ningún perfume existente: se creará. */
    CREAR,
    /** La fila es válida y coincide con un perfume existente: se actualizará. */
    ACTUALIZAR,
    /** La fila tiene errores: no se importa. */
    ERROR
}
