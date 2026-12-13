package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.isabelperfumes.catalog.FamiliaOlfativa;
import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.catalog.Concentracion;

/**
 * Convierte una fila cruda en {@link NormalizedImportRow} aplicando los
 * conversores tolerantes de {@link ImportValues} y las mismas reglas de
 * negocio que el CRUD de perfumes (precio, oferta, stock, presentación,
 * género/concentración y campos obligatorios).
 */
public final class ImportRowNormalizer {

    private ImportRowNormalizer() {
    }

    /**
     * @param raw             fila cruda con claves normalizadas
     * @param familiasPorNombre familias cargadas, indexadas con
     *                          {@link ImportValues#normalizeFamiliaKey}
     */
    public static NormalizedImportRow normalize(ImportRawRow raw,
            Map<String, FamiliaOlfativa> familiasPorNombre) {
        List<String> errores = new ArrayList<>();
        Map<String, String> v = raw.valores();

        Long id = null;
        try {
            id = ImportValues.parseIdOrNull(v.getOrDefault("id", ""));
        } catch (InvalidFieldValueException e) {
            errores.add(e.getMessage());
        }

        String nombre = v.getOrDefault("nombre", "").trim();
        if (nombre.isEmpty()) {
            errores.add("El nombre es obligatorio");
        }

        String marca = v.getOrDefault("marca", "").trim();
        if (marca.isEmpty()) {
            errores.add("La marca es obligatoria");
        }

        String descripcion = emptyToNull(v.getOrDefault("descripcion", ""));
        String piramideOlfativa = emptyToNull(v.getOrDefault("piramideolfativa", ""));

        String familiaSolicitada = v.getOrDefault("familia", "").trim();
        FamiliaOlfativa familia = null;
        if (familiaSolicitada.isEmpty()) {
            errores.add("La familia olfativa es obligatoria");
        } else {
            familia = familiasPorNombre.get(ImportValues.normalizeFamiliaKey(familiaSolicitada));
            if (familia == null) {
                errores.add(familiaNoExiste(familiaSolicitada, familiasPorNombre));
            }
        }

        Genero genero = null;
        try {
            genero = ImportValues.parseGenero(v.getOrDefault("genero", ""));
        } catch (InvalidFieldValueException e) {
            errores.add(e.getMessage());
        }

        Concentracion concentracion = null;
        try {
            concentracion = ImportValues.parseConcentracion(v.getOrDefault("concentracion", ""));
        } catch (InvalidFieldValueException e) {
            errores.add(e.getMessage());
        }

        Integer presentacionMl = null;
        String mlRaw = v.getOrDefault("presentacionml", "").trim();
        if (mlRaw.isEmpty()) {
            errores.add("La presentación es obligatoria");
        } else {
            try {
                presentacionMl = ImportValues.parseIntegerOrNull(mlRaw, "La presentación");
            } catch (InvalidFieldValueException e) {
                errores.add(e.getMessage());
            }
        }

        BigDecimal precio = null;
        String precioRaw = v.getOrDefault("precio", "").trim();
        if (precioRaw.isEmpty()) {
            errores.add("El precio es obligatorio");
        } else {
            try {
                precio = ImportValues.parsePrice(precioRaw);
            } catch (InvalidFieldValueException e) {
                errores.add(e.getMessage());
            }
        }

        BigDecimal precioOferta = null;
        String ofertaRaw = v.getOrDefault("preciooferta", "").trim();
        if (!ofertaRaw.isEmpty()) {
            try {
                precioOferta = ImportValues.parsePrice(ofertaRaw);
            } catch (InvalidFieldValueException e) {
                errores.add("Precio de oferta inválido: '" + ofertaRaw + "'");
            }
        }

        Integer stock = null;
        String stockRaw = v.getOrDefault("stock", "").trim();
        if (stockRaw.isEmpty()) {
            errores.add("El stock es obligatorio");
        } else {
            try {
                stock = ImportValues.parseIntegerOrNull(stockRaw, "El stock");
            } catch (InvalidFieldValueException e) {
                errores.add(e.getMessage());
            }
        }

        boolean replica = parseBoolean(v, "replica", errores);
        boolean destacado = parseBoolean(v, "destacado", errores);
        boolean nuevo = parseBoolean(v, "nuevo", errores);

        // Mismas reglas de negocio que el CRUD (PerfumeRules).
        if (presentacionMl != null && presentacionMl <= 0) {
            errores.add("La presentación debe ser mayor a 0 ml");
        }
        if (precio != null && precio.signum() < 0) {
            errores.add("El precio no puede ser negativo");
        }
        if (stock != null && stock < 0) {
            errores.add("El stock no puede ser negativo");
        }
        if (precioOferta != null) {
            if (precioOferta.signum() < 0) {
                errores.add("El precio de oferta no puede ser negativo");
            } else if (precio != null && precioOferta.compareTo(precio) >= 0) {
                errores.add("El precio de oferta debe ser menor al precio");
            }
        }

        return new NormalizedImportRow(raw.fila(), id, nombre, marca, descripcion,
                piramideOlfativa, familia, familiaSolicitada, genero, concentracion,
                presentacionMl, precio, precioOferta, stock, replica, destacado, nuevo,
                List.copyOf(errores));
    }

    private static boolean parseBoolean(Map<String, String> v, String key, List<String> errores) {
        try {
            return ImportValues.parseBoolean(v.getOrDefault(key, ""), key);
        } catch (InvalidFieldValueException e) {
            errores.add(e.getMessage());
            return false;
        }
    }

    /** Texto opcional: vacío → null (no se distingue ausencia de vacío). */
    private static String emptyToNull(String raw) {
        String s = raw == null ? "" : raw.trim();
        return s.isEmpty() ? null : s;
    }

    private static String familiaNoExiste(String solicitada,
            Map<String, FamiliaOlfativa> familiasPorNombre) {
        List<String> nombres = familiasPorNombre.values().stream()
                .map(FamiliaOlfativa::getNombre)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .toList();
        if (nombres.isEmpty()) {
            return "La familia olfativa '" + solicitada
                    + "' no existe. No hay familias olfativas cargadas";
        }
        return "La familia olfativa '" + solicitada
                + "' no existe. Familias válidas: " + String.join(", ", nombres);
    }
}
