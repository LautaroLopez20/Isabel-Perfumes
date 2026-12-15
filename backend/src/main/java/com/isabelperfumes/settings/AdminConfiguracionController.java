package com.isabelperfumes.settings;

import com.isabelperfumes.settings.dto.ConfiguracionResponse;
import com.isabelperfumes.settings.dto.ConfiguracionUpdateRequest;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/configuracion")
public class AdminConfiguracionController {

    private final ConfiguracionService configuracionService;

    public AdminConfiguracionController(ConfiguracionService configuracionService) {
        this.configuracionService = configuracionService;
    }

    @GetMapping
    public ConfiguracionResponse get() {
        return configuracionService.get();
    }

    @PutMapping
    public ConfiguracionResponse update(@Valid @RequestBody ConfiguracionUpdateRequest request) {
        return configuracionService.update(request);
    }
}