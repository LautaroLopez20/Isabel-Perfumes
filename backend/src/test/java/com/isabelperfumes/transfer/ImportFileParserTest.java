package com.isabelperfumes.transfer;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import com.isabelperfumes.common.BadRequestException;

class ImportFileParserTest {

    private final ImportFileParser parser = new ImportFileParser();

    private MockMultipartFile csv(String content) {
        return new MockMultipartFile("file", "perfumes.csv", "text/csv",
                content.getBytes(StandardCharsets.UTF_8));
    }

    private MockMultipartFile json(String content) {
        return new MockMultipartFile("file", "perfumes.json", "application/json",
                content.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void csvSemicolonWithBomParsesAndNumbersRows() {
        String content = "\uFEFFid;nombre;marca;familia;genero;presentacion_ml;precio;stock\n"
                + "1;Aqua;Marca;Cítrica;UNISEX;100;$15.000,50;5\n"
                + "2;Perla;Otra;Floral;MUJER;50;8000;0\n";
        List<ImportRawRow> rows = parser.parse(csv(content));

        assertEquals(2, rows.size());
        // La cabecera es la fila 1: los datos arrancan en la 2.
        assertEquals(2, rows.get(0).fila());
        assertEquals(3, rows.get(1).fila());
        assertEquals("Aqua", rows.get(0).valores().get("nombre"));
        assertEquals("$15.000,50", rows.get(0).valores().get("precio"));
        assertEquals("50", rows.get(1).valores().get("presentacionml"));
    }

    @Test
    void csvCommaDelimiterParses() {
        String content = "id,nombre,marca,precio,stock\n1,Aqua,Marca,15000,5\n";
        List<ImportRawRow> rows = parser.parse(csv(content));

        assertEquals(1, rows.size());
        assertEquals("Aqua", rows.get(0).valores().get("nombre"));
        assertEquals("15000", rows.get(0).valores().get("precio"));
    }

    @Test
    void csvQuotedEsArPriceWithCommaDecimal() {
        String content = "nombre,marca,precio,stock\nAqua,Marca,\"15.000,00\",5\n";
        List<ImportRawRow> rows = parser.parse(csv(content));

        assertEquals("15.000,00", rows.get(0).valores().get("precio"));
    }

    @Test
    void csvHeaderOnlyHasNoRows() {
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(csv("id,nombre,marca,precio,stock\n")));
        assertTrue(e.getMessage().contains("no contiene filas"));
    }

    @Test
    void csvWithoutKnownColumnsIsRejected() {
        assertThrows(BadRequestException.class,
                () -> parser.parse(csv("foo,bar\n1,2\n")));
    }

    @Test
    void jsonArrayParsesAndNumbersRows() {
        String content = "["
                + "{\"id\":1,\"nombre\":\"Aqua\",\"marca\":\"Marca\",\"precio\":15000.50,"
                + "\"stock\":5,\"replica\":true},"
                + "{\"nombre\":\"Perla\",\"marca\":\"Otra\",\"precio\":8000,\"stock\":0}"
                + "]";
        List<ImportRawRow> rows = parser.parse(json(content));

        assertEquals(2, rows.size());
        assertEquals(1, rows.get(0).fila());
        assertEquals(2, rows.get(1).fila());
        assertEquals(0, new BigDecimal("15000.50")
        .compareTo(new BigDecimal(rows.get(0).valores().get("precio"))));
        assertEquals("true", rows.get(0).valores().get("replica"));
        // Las columnas ausentes no existen en la fila (el normalizador las trata como vacías).
        assertNull(rows.get(1).valores().get("id"));
    }

    @Test
    void jsonRootObjectIsRejected() {
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(json("{\"nombre\":\"Aqua\"}")));
        assertTrue(e.getMessage().contains("array"));
    }

    @Test
    void jsonEmptyArrayIsRejected() {
        assertThrows(BadRequestException.class, () -> parser.parse(json("[]")));
    }

    @Test
    void malformedJsonIsRejected() {
        assertThrows(BadRequestException.class, () -> parser.parse(json("[{nombre: Aqua}]")));
    }

    @Test
    void emptyFileIsRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "perfumes.csv",
                "text/csv", new byte[0]);
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(file));
        assertTrue(e.getMessage().contains("vacío"));
    }

    @Test
    void unknownFormatIsRejected() {
        MockMultipartFile file = new MockMultipartFile("file", "notas.txt",
                "application/octet-stream",
                "hola mundo sin delimitadores".getBytes(StandardCharsets.UTF_8));
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(file));
        assertTrue(e.getMessage().contains("no reconocido"));
    }

    @Test
    void nonUtf8FileIsRejected() {
        // 0xC3 0x28 no es una secuencia UTF-8 válida.
        MockMultipartFile file = new MockMultipartFile("file", "perfumes.csv",
                "text/csv", new byte[]{(byte) 0xC3, 0x28, 0x2C});
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(file));
        assertTrue(e.getMessage().contains("UTF-8"));
    }

    @Test
    void formatIsDetectedByContentTypeWithoutExtension() {
        MockMultipartFile file = new MockMultipartFile("file", "catalogo",
                "application/json",
                "[{\"nombre\":\"Aqua\",\"marca\":\"Marca\"}]".getBytes(StandardCharsets.UTF_8));
        assertEquals(1, parser.parse(file).size());
    }

    @Test
    void jsonNonObjectElementIsRejected() {
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(json("[{\"nombre\":\"Aqua\"},42]")));

        assertTrue(e.getMessage().contains("objetos"));
        assertTrue(e.getMessage().contains("elemento 2"));
    }

    @Test
    void jsonColumnWithObjectValueIsRejected() {
        BadRequestException e = assertThrows(BadRequestException.class,
                () -> parser.parse(json("[{\"nombre\":{\"valor\":\"Aqua\"}}]")));

        assertTrue(e.getMessage().contains("nombre"));
        assertTrue(e.getMessage().contains("valor simple"));
    }

    @Test
    void blankLinesPreservePhysicalRowNumber() {
        String content = "id,nombre,marca,precio,stock\n"
                + "2,Aqua,Marca,15000,5\n"
                + "\n"
                + "4,Perla,Otra,8000,0\n";
        List<ImportRawRow> rows = parser.parse(csv(content));

        assertEquals(2, rows.size());
        assertEquals(2, rows.get(0).fila());
        // La línea en blanco ocupa la fila física 3: la fila 4 no se renumera.
        assertEquals(4, rows.get(1).fila());
        assertEquals("Perla", rows.get(1).valores().get("nombre"));
    }

    @Test
    void csvRowWithFewerCellsThanHeaderParsesAvailableCells() {
        String content = "id,nombre,marca,precio,stock\n1,Aqua\n";
        List<ImportRawRow> rows = parser.parse(csv(content));

        assertEquals(1, rows.size());
        assertEquals(2, rows.get(0).fila());
        assertEquals("1", rows.get(0).valores().get("id"));
        assertEquals("Aqua", rows.get(0).valores().get("nombre"));
        assertNull(rows.get(0).valores().get("marca"));
        assertNull(rows.get(0).valores().get("precio"));
        assertNull(rows.get(0).valores().get("stock"));
    }
}
