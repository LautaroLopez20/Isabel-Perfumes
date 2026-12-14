package com.isabelperfumes.transfer;

import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.isabelperfumes.common.BadRequestException;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * Detecta el formato de un archivo subido (JSON o CSV) y lo convierte en
 * filas crudas con columnas normalizadas.
 *
 * Detección (en orden): extensión del nombre, content-type y, como último
 * recurso, una ojeada al contenido (JSON si empieza por [ o {, CSV si hay
 * delimitadores). Si nada coincide → 400.
 *
 * Errores de archivo (400): vacío, sin filas, ilegible (no es UTF-8 o el
 * JSON/CSV está mal formado), formato desconocido o sin columnas reconocidas.
 */
@Component
public class ImportFileParser {

    /** Claves canónicas de columna (ya normalizadas) que entiende el import. */
    static final Set<String> KNOWN_KEYS = Set.of(
            "id", "nombre", "marca", "replica", "descripcion", "familia", "genero",
            "presentacionml", "concentracion", "precio", "preciooferta", "stock",
            "destacado", "nuevo", "piramideolfativa", "imagenes");

    /**
     * Jackson con BigDecimal para no perder decimales al leer precios del JSON
     * ({@code 15000.50} no se convierte en double).
     */
    private static final ObjectMapper JSON = JsonMapper.builder()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .build();

    /** Parsea el archivo completo. Lanza BadRequestException (HTTP 400). */
    public List<ImportRawRow> parse(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("El archivo está vacío");
        }
        byte[] content;
        try {
            content = file.getBytes();
        } catch (Exception e) {
            throw new BadRequestException("No se pudo leer el archivo");
        }
        String text = decodeUtf8(content);
        Format format = detectFormat(file.getOriginalFilename(), file.getContentType(), text);
        List<ImportRawRow> rows = format == Format.JSON ? parseJson(text) : parseCsv(text);
        if (rows.isEmpty()) {
            throw new BadRequestException("El archivo no contiene filas para importar");
        }
        return rows;
    }

    /** UTF-8 estricto: un archivo en otra codificación se considera ilegible. */
    private String decodeUtf8(byte[] content) {
        CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT);
        try {
            return decoder.decode(java.nio.ByteBuffer.wrap(content)).toString();
        } catch (CharacterCodingException e) {
            throw new BadRequestException(
                    "No se pudo leer el archivo: debe estar codificado en UTF-8");
        }
    }

    private Format detectFormat(String filename, String contentType, String text) {
        String name = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (name.endsWith(".json")) {
            return Format.JSON;
        }
        if (name.endsWith(".csv")) {
            return Format.CSV;
        }
        String type = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT);
        if (type.contains("json")) {
            return Format.JSON;
        }
        if (type.contains("csv") || type.contains("comma-separated")) {
            return Format.CSV;
        }
        // Ojeada al contenido: JSON si abre con [ o {, CSV si trae delimitadores.
        String head = stripBom(text).trim();
        if (head.startsWith("[") || head.startsWith("{")) {
            return Format.JSON;
        }
        if (head.contains(",") || head.contains(";")) {
            return Format.CSV;
        }
        throw new BadRequestException(
                "Formato de archivo no reconocido: use un archivo .json o .csv en UTF-8");
    }

    private List<ImportRawRow> parseJson(String text) {
        JsonNode root;
        try {
            root = JSON.readTree(stripBom(text));
        } catch (JsonProcessingException e) {
            throw new BadRequestException(
                    "No se pudo leer el archivo JSON: " + e.getOriginalMessage());
        } catch (RuntimeException e) {
            throw new BadRequestException("No se pudo leer el archivo JSON");
        }
        if (root == null || root.isNull()) {
            throw new BadRequestException("El archivo está vacío");
        }
        if (!root.isArray()) {
            throw new BadRequestException("El JSON debe contener un array de perfumes");
        }
        List<ImportRawRow> rows = new ArrayList<>();
        int fila = 0;
        for (JsonNode node : root) {
            fila++;
            if (!node.isObject()) {
                throw new BadRequestException(
                        "El JSON debe contener un array de objetos (elemento " + fila + ")");
            }
            Map<String, String> valores = new LinkedHashMap<>();
            node.fieldNames().forEachRemaining(fieldName -> {
                // imagenes y columnas desconocidas se ignoran en la importación.
                String key = ImportValues.normalizeKey(fieldName);
                if (!KNOWN_KEYS.contains(key) || "imagenes".equals(key)) {
                    return;
                }
                JsonNode value = node.get(fieldName);
                valores.put(key, scalarToString(value, key));
            });
            requireKnownColumns(valores.keySet());
            rows.add(new ImportRawRow(fila, valores));
        }
        return rows;
    }

    private String scalarToString(JsonNode value, String key) {
        if (value == null || value.isNull()) {
            return "";
        }
        if (!value.isValueNode()) {
            throw new BadRequestException(
                    "La columna '" + key + "' debe tener un valor simple, no un objeto o array");
        }
        if (value.isNumber()) {
            return value.decimalValue().toPlainString();
        }
        return value.asText();
    }

    private List<ImportRawRow> parseCsv(String text) {
        String content = stripBom(text);
        String headerLine = firstLine(content);
        char delimiter = detectDelimiter(headerLine);
        List<ImportRawRow> rows = new ArrayList<>();
        List<String> header = null;
        try (CSVParser parser = CSVFormat.DEFAULT.withDelimiter(delimiter)
                .withIgnoreEmptyLines(false)
                .parse(new java.io.StringReader(content))) {
            for (CSVRecord record : parser) {
                List<String> cells = new ArrayList<>();
                for (String cell : record) {
                    cells.add(cell);
                }
                if (cells.stream().allMatch(String::isBlank)) {
                    // Líneas vacías: no son filas (la numeración física no cambia).
                    continue;
                }
                if (header == null) {
                    header = cells.stream().map(ImportValues::normalizeKey).toList();
                    requireKnownColumns(header);
                    continue;
                }
                Map<String, String> valores = new LinkedHashMap<>();
                for (int i = 0; i < header.size() && i < cells.size(); i++) {
                    String key = header.get(i);
                    if (KNOWN_KEYS.contains(key) && !"imagenes".equals(key)) {
                        valores.put(key, cells.get(i));
                    }
                }
                // Fila 1 = cabecera: los datos arrancan en la 2.
                rows.add(new ImportRawRow((int) record.getRecordNumber(), valores));
            }
        } catch (BadRequestException e) {
            throw e;
        } catch (Exception e) {
            throw new BadRequestException("No se pudo leer el archivo CSV");
        }
        if (header == null) {
            throw new BadRequestException("El archivo está vacío");
        }
        return rows;
    }

    /**
     * Elimitador: se cuentan {@code ,} y {@code ;} fuera de comillas en la
     * línea de cabecera; gana el más frecuente (por defecto coma).
     */
    private char detectDelimiter(String headerLine) {
        int commas = 0;
        int semicolons = 0;
        boolean inQuotes = false;
        for (int i = 0; i < headerLine.length(); i++) {
            char c = headerLine.charAt(i);
            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (!inQuotes && c == ',') {
                commas++;
            } else if (!inQuotes && c == ';') {
                semicolons++;
            }
        }
        return semicolons > commas ? ';' : ',';
    }

    /** Primera línea con contenido (para elegir el delimitador). */
    private String firstLine(String content) {
        int start = 0;
        while (start < content.length()) {
            int end = start;
            boolean inQuotes = false;
            while (end < content.length()) {
                char c = content.charAt(end);
                if (c == '"') {
                    inQuotes = !inQuotes;
                } else if (!inQuotes && (c == '\n' || c == '\r')) {
                    break;
                }
                end++;
            }
            String line = content.substring(start, end);
            if (!line.isBlank()) {
                return line;
            }
            start = end;
            while (start < content.length()
                    && (content.charAt(start) == '\n' || content.charAt(start) == '\r')) {
                start++;
            }
        }
        return "";
    }

    /** Sin columnas conocidas → el archivo no es un export nuestro. */
    private void requireKnownColumns(Iterable<String> keys) {
        for (String key : keys) {
            if (KNOWN_KEYS.contains(key)) {
                return;
            }
        }
        throw new BadRequestException(
                "El archivo no tiene columnas reconocidas (se esperaba, por ejemplo, 'nombre')");
    }

    private String stripBom(String text) {
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private enum Format {
        JSON, CSV
    }
}
