package com.isabelperfumes.transfer;

import java.util.Map;

/**
 * Fila cruda de un archivo importado, ya separada en columnas.
 * Los nombres de columna vienen normalizados (minúsculas, sin guiones
 * bajos, espacios ni guiones; ver ImportValues.normalizeKey).
 * fila: en CSV es la fila física (la cabecera es la 1); en JSON es la
 * posición del objeto dentro del array (desde 1).
 */
public record ImportRawRow(int fila, Map<String, String> valores) {
}
