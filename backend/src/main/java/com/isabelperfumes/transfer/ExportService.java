package com.isabelperfumes.transfer;

import java.io.IOException;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.isabelperfumes.catalog.Perfume;
import com.isabelperfumes.catalog.PerfumeRepository;
import com.isabelperfumes.catalog.Imagen;
import com.isabelperfumes.transfer.dto.ExportRow;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Exportación del catálogo en JSON canónico o CSV.
 *
 * <ul>
 *   <li>JSON: array de objetos con los campos del modelo en snake_case
 *       (nombre, marca, replica, descripcion, familia por nombre, genero,
 *       presentacion_ml, concentracion, precio, precio_oferta, stock,
 *       destacado, nuevo, piramide_olfativa) más {@code id} e
 *       {@code imagenes} (solo URLs, como referencia).</li>
 *   <li>CSV: una fila por perfume con las mismas columnas
 *       ({@code imagenes} unidas por {@code ;}), UTF-8 con BOM para que
 *       Excel lo abra bien, precios en formato es-AR ({@code 15.000,00}).</li>
 * </ul>
 */
@Service
public class ExportService {

    private static final String CSV_BOM = "\uFEFF";

    /** JSON canónico en snake_case; nulls siempre incluidos. */
    private static final ObjectMapper JSON = JsonMapper.builder()
            .propertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
            .serializationInclusion(JsonInclude.Include.ALWAYS)
            .enable(SerializationFeature.INDENT_OUTPUT)
            .build();

    private static final List<String> CSV_HEADER = List.of(
            "id", "nombre", "marca", "replica", "descripcion", "familia", "genero",
            "presentacion_ml", "concentracion", "precio", "precio_oferta", "stock",
            "destacado", "nuevo", "piramide_olfativa", "imagenes");

    private final PerfumeRepository perfumeRepository;

    public ExportService(PerfumeRepository perfumeRepository) {
        this.perfumeRepository = perfumeRepository;
    }

    /** Catálogo completo en UTF-8, ordenado por id para salida estable. */
    @Transactional(readOnly = true)
    public byte[] exportJson() {
        try {
            return JSON.writeValueAsBytes(rows());
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo generar el JSON de exportación", e);
        }
    }

    /** CSV con BOM UTF-8, delimitador coma y precios en formato es-AR. */
    @Transactional(readOnly = true)
    public byte[] exportCsv() {
        StringWriter writer = new StringWriter();
        try (CSVPrinter printer = new CSVPrinter(writer, CSVFormat.DEFAULT)) {
            // toArray() hace que se use printRecord(Object...) y salgan 16 celdas,
            // no la List como una sola celda.
            printer.printRecord(CSV_HEADER.toArray());
            for (ExportRow row : rows()) {
                printer.printRecord(
                        text(row.id()),
                        row.nombre(),
                        row.marca(),
                        row.replica(),
                        text(row.descripcion()),
                        text(row.familia()),
                        row.genero() != null ? row.genero().name() : "",
                        text(row.presentacionMl()),
                        row.concentracion() != null ? row.concentracion().name() : "",
                        formatArs(row.precio()),
                        row.precioOferta() != null ? formatArs(row.precioOferta()) : "",
                        text(row.stock()),
                        row.destacado(),
                        row.nuevo(),
                        text(row.piramideOlfativa()),
                        String.join(";", row.imagenes()));
            }
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo generar el CSV de exportación", e);
        }
        return (CSV_BOM + writer).getBytes(StandardCharsets.UTF_8);
    }

    private List<ExportRow> rows() {
        List<Perfume> perfumes = perfumeRepository.findAll(Sort.by(Sort.Direction.ASC, "id"));
        return perfumes.stream().map(this::toRow).toList();
    }

    private ExportRow toRow(Perfume perfume) {
        List<String> imagenes = perfume.getImagenes().stream()
                .map(Imagen::getUrl)
                .toList();
        return new ExportRow(
                perfume.getId(),
                perfume.getNombre(),
                perfume.getMarca(),
                perfume.isReplica(),
                perfume.getDescripcion(),
                perfume.getFamiliaOlfativa() != null ? perfume.getFamiliaOlfativa().getNombre() : null,
                perfume.getGenero(),
                perfume.getPresentacionMl(),
                perfume.getConcentracion(),
                perfume.getPrecio(),
                perfume.getPrecioOferta(),
                perfume.getStock(),
                perfume.isDestacado(),
                perfume.isNuevo(),
                perfume.getPiramideOlfativa(),
                imagenes);
    }

    private static String text(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    /** Precio ARS en formato es-AR: 15000.00 → "15.000,00". */
    static String formatArs(BigDecimal value) {
        if (value == null) {
            return "";
        }
        String plain = value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        int dot = plain.indexOf('.');
        String entero = plain.substring(0, dot);
        String decimal = plain.substring(dot + 1);
        StringBuilder grouped = new StringBuilder();
        int start = 0;
        if (entero.startsWith("-")) {
            grouped.append('-');
            start = 1;
        }
        // Agrupar de derecha a izquierda: separador cuando quedan múltiplos de 3 dígitos.
        for (int i = start; i < entero.length(); i++) {
            if (i > start && (entero.length() - i) % 3 == 0) {
                grouped.append('.');
            }
            grouped.append(entero.charAt(i));
        }
        return grouped.append(',').append(decimal).toString();
    }
}
