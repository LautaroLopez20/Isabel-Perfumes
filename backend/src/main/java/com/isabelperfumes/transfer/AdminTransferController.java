package com.isabelperfumes.transfer;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

import com.isabelperfumes.common.BadRequestException;
import com.isabelperfumes.transfer.dto.ImportCommitResponse;
import com.isabelperfumes.transfer.dto.ImportRowResponse;

import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints admin de import/export (requieren sesión: quedan bajo
 * /api/admin/**).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminTransferController {

    private final ExportService exportService;
    private final ImportService importService;

    public AdminTransferController(ExportService exportService, ImportService importService) {
        this.exportService = exportService;
        this.importService = importService;
    }

    /** Descarga el catálogo en JSON (por defecto) o CSV. */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(name = "format", defaultValue = "json") String format) {
        String requested = format == null ? "" : format.trim().toLowerCase(Locale.ROOT);
        return switch (requested) {
            case "json" -> download(exportService.exportJson(),
                    MediaType.APPLICATION_JSON, "perfumes.json");
            case "csv" -> download(exportService.exportCsv(),
                    new MediaType("text", "csv", StandardCharsets.UTF_8), "perfumes.csv");
            default -> throw new BadRequestException(
                    "Formato de exportación no soportado: " + format + " (use json o csv)");
        };
    }

    /** Vista previa obligatoria: parsea y resuelve sin escribir nada. */
    @PostMapping("/import/preview")
    public List<ImportRowResponse> preview(@RequestParam("file") MultipartFile file) {
        return importService.preview(file);
    }

    /** Confirma la importación: guarda solo las filas válidas. */
    @PostMapping("/import/commit")
    public ImportCommitResponse commit(@RequestParam("file") MultipartFile file) {
        return importService.commit(file);
    }

    private ResponseEntity<byte[]> download(byte[] content, MediaType mediaType, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(mediaType);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(filename)
                .build());
        return new ResponseEntity<>(content, headers, HttpStatus.OK);
    }
}
