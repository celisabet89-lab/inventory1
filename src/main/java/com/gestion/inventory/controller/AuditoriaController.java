package com.gestion.inventory.controller;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.gestion.inventory.domain.AuditoriaRegistro;
import com.gestion.inventory.sevice.AuditoriaService;

@RestController
@RequestMapping("/api/auditoria")
@CrossOrigin(origins = "*")
public class AuditoriaController {

    private final AuditoriaService service;

    public AuditoriaController(AuditoriaService service) {
        this.service = service;
    }

    @GetMapping
    public Map<String, Object> listar(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta) {
        int pagina = Math.max(page, 0);
        int tamano = Math.min(Math.max(size, 1), 200);
        Page<AuditoriaRegistro> p = service.listar(usuario,
                desde == null ? null : desde.atStartOfDay(),
                hasta == null ? null : hasta.plusDays(1).atStartOfDay().minusNanos(1),
                PageRequest.of(pagina, tamano));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("content", p.getContent());
        res.put("page", p.getNumber());
        res.put("size", p.getSize());
        res.put("totalElements", p.getTotalElements());
        res.put("totalPages", p.getTotalPages());
        return res;
    }

    @GetMapping("/verificar")
    public Map<String, Object> verificar() {
        return service.verificar();
    }
}
