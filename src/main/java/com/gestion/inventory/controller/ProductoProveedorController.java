package com.gestion.inventory.controller;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.sevice.ProductoProveedorService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/producto-proveedor")
@CrossOrigin("*")
@RequiredArgsConstructor
public class ProductoProveedorController {

    private final ProductoProveedorService servicio;

    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(required = false) Long productoId,
                                            @RequestParam(required = false) Long proveedorId) {
        return servicio.listar(productoId, proveedorId);
    }

    @PostMapping
    @Transactional
    public Map<String, Object> guardar(@RequestBody Map<String, Object> body) {
        Long productoId = aLong(body.get("productoId"));
        Long proveedorId = aLong(body.get("proveedorId"));
        BigDecimal precio = body.get("precioCompra") == null ? null : new BigDecimal(body.get("precioCompra").toString());
        if (productoId == null || proveedorId == null)
            throw new ValidacionException("Producto y proveedor son obligatorios.");
        if (precio == null || precio.signum() < 0)
            throw new ValidacionException("El precio de compra es obligatorio y no puede ser negativo.");
        return servicio.guardar(productoId, proveedorId, precio);
    }

    @PutMapping("/{id}")
    @Transactional
    public Map<String, Object> editar(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        body.put("productoId", id / 100000L);
        body.put("proveedorId", id % 100000L);
        return guardar(body);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        return servicio.eliminar(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }

    private static Long aLong(Object o) {
        if (o == null || o.toString().isBlank()) return null;
        return Long.valueOf(o.toString());
    }
}
