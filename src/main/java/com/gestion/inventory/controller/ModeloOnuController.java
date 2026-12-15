package com.gestion.inventory.controller;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.domain.MarcaOnu;
import com.gestion.inventory.domain.ModeloOnu;
import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.repository.MarcaOnuRepository;
import com.gestion.inventory.repository.ModeloOnuRepository;
import com.gestion.inventory.repository.OnuRepository;

@RestController
@RequestMapping("/api/modelo-onu")
@CrossOrigin(origins = "*")
public class ModeloOnuController {

    @Autowired ModeloOnuRepository repo;
    @Autowired MarcaOnuRepository marcas;
    @Autowired OnuRepository onus;
    @Autowired com.gestion.inventory.repository.ProductRepository productos;

    @GetMapping
    @Transactional
    public List<ModeloOnu> getAll(@RequestParam(required = false) Long marcaId) {
        if (repo.count() == 0) sembrarDesdeOnus();
        List<ModeloOnu> lista = marcaId == null ? repo.findAll() : repo.findByMarcaId(marcaId);
        lista.sort(Comparator.comparing((ModeloOnu m) -> m.getMarca() == null ? "" : m.getMarca().getNombre(), String.CASE_INSENSITIVE_ORDER)
                .thenComparing(m -> m.getNombre() == null ? "" : m.getNombre(), String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    private void sembrarDesdeOnus() {
        for (Onu o : onus.findAll()) {
            if (o.getMarca() == null || o.getMarca().isBlank() || o.getModelo() == null || o.getModelo().isBlank()) continue;
            MarcaOnu marca = marcas.findFirstByNombreIgnoreCase(o.getMarca().trim()).orElse(null);
            if (marca == null) continue;
            String nombre = o.getModelo().trim();
            if (repo.findFirstByMarcaIdAndNombreIgnoreCase(marca.getId(), nombre).isPresent()) continue;
            ModeloOnu m = new ModeloOnu();
            m.setMarca(marca);
            m.setNombre(nombre);
            repo.save(m);
        }
    }

    @PostMapping
    public ResponseEntity<?> save(@RequestBody ModeloOnu body) {
        String nombre = body.getNombre() == null ? "" : body.getNombre().trim();
        if (nombre.isEmpty()) return error("El nombre del modelo es obligatorio");
        MarcaOnu marca = marcaDe(body);
        if (marca == null) return error("Elige la marca del modelo");
        if (repo.findFirstByMarcaIdAndNombreIgnoreCase(marca.getId(), nombre).isPresent())
            return error("El modelo \"" + nombre + "\" ya existe en " + marca.getNombre());
        body.setId(null);
        body.setNombre(nombre);
        body.setMarca(marca);
        return ResponseEntity.ok(repo.save(body));
    }

    @PutMapping("/{id}")
    @Transactional
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody ModeloOnu body) {
        ModeloOnu m = repo.findById(id).orElse(null);
        if (m == null) return error("Modelo no encontrado");
        String nombre = body.getNombre() == null ? "" : body.getNombre().trim();
        if (nombre.isEmpty()) return error("El nombre del modelo es obligatorio");
        MarcaOnu marca = marcaDe(body);
        if (marca == null) return error("Elige la marca del modelo");
        ModeloOnu otro = repo.findFirstByMarcaIdAndNombreIgnoreCase(marca.getId(), nombre).orElse(null);
        if (otro != null && !otro.getId().equals(id)) return error("El modelo \"" + nombre + "\" ya existe en " + marca.getNombre());

        String marcaAnterior = m.getMarca() == null ? null : m.getMarca().getNombre();
        String anterior = m.getNombre();
        if (anterior != null && marcaAnterior != null
                && (!anterior.equals(nombre) || !marcaAnterior.equalsIgnoreCase(marca.getNombre()))) {
            for (Onu o : onus.findByMarcaIgnoreCase(marcaAnterior)) {
                if (anterior.equalsIgnoreCase(o.getModelo())) {
                    o.setModelo(nombre);
                    o.setMarca(marca.getNombre());
                    onus.save(o);
                }
            }
        }
        m.setNombre(nombre);
        m.setDescripcion(body.getDescripcion());
        m.setMarca(marca);
        ModeloOnu guardado = repo.save(m);
        productos.findFirstByArticuloIgnoreCase(com.gestion.inventory.sevice.OnuStockService.nombreProducto(marca.getNombre(), nombre));
        return ResponseEntity.ok(guardado);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {
        ModeloOnu m = repo.findById(id).orElse(null);
        if (m == null) return error("Modelo no encontrado");
        if (m.getMarca() != null) {
            for (Onu o : onus.findByMarcaIgnoreCase(m.getMarca().getNombre())) {
                if (m.getNombre() != null && m.getNombre().equalsIgnoreCase(o.getModelo()))
                    return error("No se puede eliminar: hay ONUs del modelo " + m.getNombre());
            }
        }
        repo.deleteById(id);
        return ResponseEntity.ok().build();
    }

    private MarcaOnu marcaDe(ModeloOnu body) {
        if (body.getMarca() == null || body.getMarca().getId() == null) return null;
        return marcas.findById(body.getMarca().getId()).orElse(null);
    }

    private ResponseEntity<?> error(String msg) {
        return ResponseEntity.badRequest().body(Map.of("message", msg));
    }
}
