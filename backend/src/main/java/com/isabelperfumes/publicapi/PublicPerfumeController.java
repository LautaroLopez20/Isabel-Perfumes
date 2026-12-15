package com.isabelperfumes.publicapi;

import java.util.List;

import com.isabelperfumes.catalog.Genero;
import com.isabelperfumes.common.PageResponse;
import com.isabelperfumes.publicapi.dto.PublicPerfumeResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/perfumes")
public class PublicPerfumeController {

    private final PublicPerfumeQueryService publicPerfumeQueryService;

    public PublicPerfumeController(PublicPerfumeQueryService publicPerfumeQueryService) {
        this.publicPerfumeQueryService = publicPerfumeQueryService;
    }

    @GetMapping
    public PageResponse<PublicPerfumeResponse> list(
            @RequestParam(name = "search", required = false) String search,
            @RequestParam(name = "familiaId", required = false) Long familiaId,
            @RequestParam(name = "genero", required = false) Genero genero,
            @RequestParam(name = "marca", required = false) String marca,
            @RequestParam(name = "disponible", required = false) Boolean disponible,
            @RequestParam(name = "oferta", required = false) Boolean oferta,
            @RequestParam(name = "replica", required = false) Boolean replica,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "24") int size) {
        return publicPerfumeQueryService.list(search, familiaId, genero, marca, disponible, oferta,
                replica, page, size);
    }

    @GetMapping("/destacados")
    public List<PublicPerfumeResponse> destacados(
            @RequestParam(name = "limit", defaultValue = "8") int limit) {
        return publicPerfumeQueryService.destacados(limit);
    }

    @GetMapping("/{id}")
    public PublicPerfumeResponse get(@PathVariable(name = "id") Long id) {
        return publicPerfumeQueryService.getById(id);
    }
}
