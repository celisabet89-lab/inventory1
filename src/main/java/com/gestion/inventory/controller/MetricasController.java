package com.gestion.inventory.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.gestion.inventory.sevice.RendimientoService;

@RestController
@RequestMapping("/api/metricas")
@CrossOrigin(origins = "*")
public class MetricasController {

    private final RendimientoService service;

    public MetricasController(RendimientoService service) {
        this.service = service;
    }

    @GetMapping("/rendimiento")
    public Map<String, Object> rendimiento() {
        return service.resumen();
    }
}
