package com.gestion.inventory.controller;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.domain.UsoMaterial;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.domain.AsignacionMaterial;
import com.gestion.inventory.repository.AsignacionMaterialRepository;
@RestController
@RequestMapping("/api/uso-material")
@CrossOrigin(origins = "*")
public class UsoMaterialController {

    @Autowired AsignacionMaterialRepository repo;
    @Autowired ProductRepository productos;

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(required = false) Long tecnicoId,
                                            @RequestParam(required = false) Long clienteId,
                                            @RequestParam(required = false) String tipo,
                                            @RequestParam(required = false) String desde,
                                            @RequestParam(required = false) String hasta) {
        LocalDate d = fecha(desde), h = fecha(hasta);
        String t = tipo == null ? "" : tipo.trim().toUpperCase();
        List<UsoMaterial> todos = new ArrayList<>();
        for (AsignacionMaterial a : repo.findAll()) todos.addAll(a.getUsos());
        todos.sort(Comparator.comparing(UsoMaterial::getFechaHora, Comparator.nullsLast(Comparator.reverseOrder())));
        return todos.stream()
                .filter(u -> tecnicoId == null || Objects.equals(u.getTecnicoId(), tecnicoId))
                .filter(u -> clienteId == null || Objects.equals(u.getClienteId(), clienteId))
                .filter(u -> t.isEmpty() || t.equals(u.getTipo()))
                .filter(u -> d == null || (u.getFechaHora() != null && !u.getFechaHora().toLocalDate().isBefore(d)))
                .filter(u -> h == null || (u.getFechaHora() != null && !u.getFechaHora().toLocalDate().isAfter(h)))
                .map(this::aContrato)
                .collect(Collectors.toList());
    }
    private Map<String, Object> aContrato(UsoMaterial u) {
        Map<String, Object> prod = new LinkedHashMap<>();
        prod.put("idProducto", u.getProductoId());
        prod.put("articulo", u.getProducto());
        Object um = null;
        if (u.getProductoId() != null) {
            var p = productos.findById(u.getProductoId()).orElse(null);
            if (p != null && p.getUnidadMedida() != null) um = p.getUnidadMedida().getNombre();
        }
        prod.put("unidadMedida", um);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("asignacionId", u.getAsignacionId());
        m.put("producto", prod);
        m.put("tecnicoId", u.getTecnicoId());
        m.put("tecnicoNombre", u.getTecnicoNombre());
        m.put("cantidad", u.getCantidad());
        m.put("tipo", u.getTipo());
        m.put("clienteId", u.getClienteId());
        m.put("clienteNombre", u.getClienteNombre());
        m.put("zona", u.getZona());
        m.put("clienteCi", u.getClienteCi());
        m.put("numeroContrato", u.getClienteContrato());
        m.put("fechaHora", u.getFechaHora());
        m.put("detalle", u.getDetalle());
        return m;
    }


    private LocalDate fecha(String s) {
        try { return s == null || s.isBlank() ? null : LocalDate.parse(s.trim()); } catch (Exception e) { return null; }
    }
}
