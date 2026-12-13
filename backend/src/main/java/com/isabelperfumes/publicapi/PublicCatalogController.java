package com.isabelperfumes.publicapi;

import java.util.List;

import com.isabelperfumes.catalog.dto.FamiliaOlfativaResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public")
public class PublicCatalogController {

    private final PublicCatalogService publicCatalogService;

    public PublicCatalogController(PublicCatalogService publicCatalogService) {
        this.publicCatalogService = publicCatalogService;
    }

    @GetMapping("/familias")
    public List<FamiliaOlfativaResponse> familias() {
        return publicCatalogService.familias();
    }

    @GetMapping("/marcas")
    public List<String> marcas() {
        return publicCatalogService.marcas();
    }
}
