package com.isabelperfumes.catalog;

import com.isabelperfumes.catalog.dto.MetricasResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/metricas")
public class AdminMetricasController {

    private final PerfumeService perfumeService;

    public AdminMetricasController(PerfumeService perfumeService) {
        this.perfumeService = perfumeService;
    }

    @GetMapping
    public MetricasResponse metricas() {
        return perfumeService.getMetricas();
    }
}
