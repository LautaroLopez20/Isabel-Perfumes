package com.isabelperfumes.catalog;

import java.util.List;

import com.isabelperfumes.catalog.dto.FamiliaOlfativaRequest;
import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;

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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/familias")
public class AdminFamiliaController {

    private final FamiliaOlfativaService familiaOlfativaService;

    public AdminFamiliaController(FamiliaOlfativaService familiaOlfativaService) {
        this.familiaOlfativaService = familiaOlfativaService;
    }

    @GetMapping
    public List<FamiliaOlfativaResponse> list() {
        return familiaOlfativaService.list();
    }

    @PostMapping
    public ResponseEntity<FamiliaOlfativaResponse> create(
            @Valid @RequestBody FamiliaOlfativaRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(familiaOlfativaService.create(request));
    }

    @PutMapping("/{id}")
    public FamiliaOlfativaResponse update(@PathVariable(name = "id") Long id,
                                          @Valid @RequestBody FamiliaOlfativaRequest request) {
        return familiaOlfativaService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable(name = "id") Long id) {
        familiaOlfativaService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
