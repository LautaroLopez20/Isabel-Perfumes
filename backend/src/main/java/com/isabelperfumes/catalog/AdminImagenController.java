package com.isabelperfumes.catalog;

import java.util.List;

import com.isabelperfumes.catalog.dto.ImagenOrdenRequest;
import com.isabelperfumes.catalog.dto.ImagenResponse;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Endpoints admin de gestión de imágenes por perfume.
 * Todos quedan bajo /api/admin/** (requieren sesión).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminImagenController {

    private final ImagenService imagenService;

    public AdminImagenController(ImagenService imagenService) {
        this.imagenService = imagenService;
    }

    @GetMapping("/perfumes/{id}/imagenes")
    public List<ImagenResponse> list(@PathVariable(name = "id") Long id) {
        return imagenService.list(id);
    }

    @PostMapping("/perfumes/{id}/imagenes")
    public ResponseEntity<List<ImagenResponse>> upload(@PathVariable(name = "id") Long id,
            @RequestParam("files") List<MultipartFile> files) {
        return ResponseEntity.status(HttpStatus.CREATED).body(imagenService.upload(id, files));
    }

    @PutMapping("/perfumes/{id}/imagenes/orden")
    public List<ImagenResponse> reorder(@PathVariable(name = "id") Long id,
            @Valid @RequestBody ImagenOrdenRequest request) {
        return imagenService.reorder(id, request);
    }

    @DeleteMapping("/imagenes/{id}")
    public ResponseEntity<Void> delete(@PathVariable(name = "id") Long id) {
        imagenService.delete(id);
        return ResponseEntity.noContent().build();
    }
}