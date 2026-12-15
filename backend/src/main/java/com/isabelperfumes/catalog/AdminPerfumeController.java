package com.isabelperfumes.catalog;

import com.isabelperfumes.catalog.dto.EtiquetaUpdateRequest;
import com.isabelperfumes.catalog.dto.PerfumeCreateRequest;
import com.isabelperfumes.catalog.dto.PerfumeResponse;
import com.isabelperfumes.catalog.dto.PerfumeUpdateRequest;
import com.isabelperfumes.catalog.dto.StockUpdateRequest;
import com.isabelperfumes.common.PageResponse;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/perfumes")
public class AdminPerfumeController {

    private final AdminPerfumeQueryService queryService;
    private final PerfumeService perfumeService;

    public AdminPerfumeController(AdminPerfumeQueryService queryService,
                                  PerfumeService perfumeService) {
        this.queryService = queryService;
        this.perfumeService = perfumeService;
    }

    @GetMapping
    public PageResponse<PerfumeResponse> list(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "familiaId", required = false) Long familiaId,
            @RequestParam(name = "genero", required = false) Genero genero,
            @RequestParam(name = "stock", required = false) StockFilter stock,
            @RequestParam(name = "conFoto", required = false) Boolean conFoto,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "24") int size) {
        return queryService.list(search, familiaId, genero, stock, conFoto, page, size);
    }

    @GetMapping("/{id}")
    public PerfumeResponse get(@PathVariable(name = "id") Long id) {
        return perfumeService.getById(id);
    }

    @PostMapping
    public ResponseEntity<PerfumeResponse> create(@Valid @RequestBody PerfumeCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(perfumeService.create(request));
    }

    @PutMapping("/{id}")
    public PerfumeResponse update(@PathVariable(name = "id") Long id,
                                  @Valid @RequestBody PerfumeUpdateRequest request) {
        return perfumeService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable(name = "id") Long id) {
        perfumeService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/stock")
    public PerfumeResponse updateStock(@PathVariable(name = "id") Long id,
                                       @Valid @RequestBody StockUpdateRequest request) {
        return perfumeService.updateStock(id, request.stock());
    }

    @PatchMapping("/{id}/etiquetas")
    public PerfumeResponse updateEtiquetas(@PathVariable(name = "id") Long id,
                                           @RequestBody EtiquetaUpdateRequest request) {
        return perfumeService.updateEtiquetas(id, request);
    }
}
