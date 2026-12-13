package com.isabelperfumes.publicapi;

import com.isabelperfumes.publicapi.dto.PublicConfigResponse;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/config")
public class PublicConfigController {

    private final PublicConfigService publicConfigService;

    public PublicConfigController(PublicConfigService publicConfigService) {
        this.publicConfigService = publicConfigService;
    }

    @GetMapping
    public PublicConfigResponse get() {
        return publicConfigService.get();
    }
}
