package com.gestion.inventory.controller;

import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.sevice.HistorialPrecioService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/historial-precio")
@CrossOrigin("*")
@RequiredArgsConstructor
public class HistorialPrecioController {

    private final HistorialPrecioService servicio;

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(required = false) Long productoId) {
        return servicio.listar(productoId);
    }
}
