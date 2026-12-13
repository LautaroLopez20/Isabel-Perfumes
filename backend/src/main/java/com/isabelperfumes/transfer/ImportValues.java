package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.util.Locale;

import com.isabelperfumes.catalog.Concentracion;
import com.isabelperfumes.catalog.Genero;

/**
 * Conversores tolerantes usados por la importación (JSON y CSV).
 *
 * Criterios de parseo documentados:
 *
 * <ul>
 *   <li><b>Clave de columna</b>: minúsculas, sin guiones bajos, guiones ni
 *       espacios; así {@code presentacion_ml}, {@code presentacionMl} y
 *       {@code PRESENTACION ML} son la misma columna. {@code familia_olfativa}
 *       se acepta como alias de {@code familia}.</li>
 *   <li><b>Precios</b> (formato es-AR o plano, con {@code $} opcional):
 *       con ambos separadores, el último es el decimal ({@code 1.234,56} y
 *       {@code 1,234.56}); solo coma → decimal es-AR ({@code 15000,50});
 *       varios puntos o varias comas → miles ({@code 1.234.567});
 *       un solo punto → miles si tiene exactamente 3 decimales y la parte
 *       entera tiene 1 a 3 dígitos ({@code 15.000}), si no decimal
 *       ({@code 15000.50}). Se normaliza a 2 decimales (HALF_UP).</li>
 *   <li><b>Booleanos</b>: {@code true/false}, {@code si/sí}, {@code no},
 *       {@code 1/0} (sin distinción de mayúsculas ni acentos). Vacío → false.</li>
 *   <li><b>Género / concentración</b>: sin distinción de mayúsculas ni
 *       acentos ({@code hombre}, {@code MUJER}, {@code edt}…). El género es
 *       obligatorio; la concentración, opcional.</li>
 *   <li><b>Enteros</b> (id, presentación, stock): solo dígitos con signo
 *       opcional; sin separadores de miles.</li>
 * </ul>
 */
public final class ImportValues {

    private ImportValues() {
    }

    /** Normaliza el nombre de una columna para compararlas sin ruido. */
    public static String normalizeKey(String raw) {
        if (raw == null) {
            return "";
        }
        String key = stripAccents(raw).toLowerCase(Locale.ROOT)
                .replace("_", "").replace("-", "").replace(" ", "").trim();
        return "familiaolfativa".equals(key) ? "familia" : key;
    }

    /** Quita acentos/diacríticos (NFD + marcas combinantes). */
    public static String stripAccents(String raw) {
        if (raw == null) {
            return "";
        }
        String nfd = Normalizer.normalize(raw, Normalizer.Form.NFD);
        return nfd.replaceAll("\\p{M}+", "");
    }

    /** Clave insensible a mayúsculas y acentos para comparar familias. */
    public static String normalizeFamiliaKey(String raw) {
        return stripAccents(raw).replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Clave natural del producto (nombre + marca + presentación): solo
     * sensible a mayúsculas, igual que lower() en la BD.
     */
    public static String productKey(String nombre, String marca, Integer presentacionMl) {
        return nombre.toLowerCase(Locale.ROOT) + "|" + marca.toLowerCase(Locale.ROOT)
                + "|" + presentacionMl;
    }

    /**
     * Parsea un precio con tolerancia es-AR / plano. Lanza
     * InvalidFieldValueException si no es interpretable.
     */
    public static BigDecimal parsePrice(String raw) {
        String s = raw.replace("\u00A0", "").replace("\u202F", "").replaceAll("\\s+", "");
        String sign = "";
        if (s.startsWith("-")) {
            sign = "-";
            s = s.substring(1);
        } else if (s.startsWith("+")) {
            s = s.substring(1);
        }
        s = s.replace("$", "");
        if (s.isEmpty() || !s.matches("[0-9.,]+")) {
            throw new InvalidFieldValueException("Precio inválido: '" + raw + "'");
        }
        int dots = count(s, '.');
        int commas = count(s, ',');
        if (dots > 0 && commas > 0) {
            // El último separador visto es el decimal; el otro es de miles.
            if (s.lastIndexOf('.') > s.lastIndexOf(',')) {
                s = s.replace(",", "");
            } else {
                s = s.replace(".", "").replace(',', '.');
            }
        } else if (commas > 0) {
            // es-AR: la coma es decimal; con varias comas son miles (1,234,567).
            s = commas == 1 ? s.replace(',', '.') : s.replace(",", "");
        } else if (dots > 1) {
            s = s.replace(".", "");
        } else if (dots == 1) {
            String intPart = s.substring(0, s.indexOf('.'));
            String frac = s.substring(s.indexOf('.') + 1);
            boolean miles = frac.matches("\\d{3}") && intPart.matches("\\d{1,3}");
            if (miles) {
                // El punto es separador de miles: se quita, conservando la
                // fracción ("15.000" → 15000, no 15).
                s = intPart + frac;
            }
        }
        BigDecimal value;
        try {
            value = new BigDecimal(sign + s);
        } catch (NumberFormatException e) {
            throw new InvalidFieldValueException("Precio inválido: '" + raw + "'");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Entero opcional: vacío → null; si no, debe ser numérico. */
    public static Integer parseIntegerOrNull(String raw, String label) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (!s.matches("-?\\d+")) {
            throw new InvalidFieldValueException(label + " debe ser un número entero");
        }
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            throw new InvalidFieldValueException(label + " fuera de rango: '" + raw + "'");
        }
    }

    /** id opcional: vacío → null; si no, debe ser numérico. */
    public static Long parseIdOrNull(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) {
            return null;
        }
        if (!s.matches("-?\\d+")) {
            throw new InvalidFieldValueException("El id debe ser un número entero");
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            throw new InvalidFieldValueException("El id está fuera de rango: '" + raw + "'");
        }
    }

    /** Booleano tolerante; vacío → false. */
    public static boolean parseBoolean(String raw, String label) {
        String s = stripAccents(raw == null ? "" : raw).trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty()) {
            return false;
        }
        return switch (s) {
            case "true", "si", "1" -> true;
            case "false", "no", "0" -> false;
            default -> throw new InvalidFieldValueException(
                    "El campo '" + label + "' debe ser true/false, si/no o 1/0 (recibido: '"
                            + raw + "')");
        };
    }

    /** Género obligatorio, tolerante a mayúsculas y acentos. */
    public static Genero parseGenero(String raw) {
        String s = stripAccents(raw == null ? "" : raw).trim().toUpperCase(Locale.ROOT);
        if (s.isEmpty()) {
            throw new InvalidFieldValueException("El género es obligatorio");
        }
        try {
            return Genero.valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new InvalidFieldValueException(
                    "Género inválido: '" + raw + "'. Valores válidos: HOMBRE, MUJER, UNISEX");
        }
    }

    /** Concentración opcional, tolerante a mayúsculas y acentos. */
    public static Concentracion parseConcentracion(String raw) {
        String s = stripAccents(raw == null ? "" : raw).trim().toUpperCase(Locale.ROOT);
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Concentracion.valueOf(s);
        } catch (IllegalArgumentException e) {
            throw new InvalidFieldValueException(
                    "Concentración inválida: '" + raw + "'. Valores válidos: EDT, EDP, PARFUM");
        }
    }

    private static int count(String s, char c) {
        int n = 0;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) == c) {
                n++;
            }
        }
        return n;
    }
}
