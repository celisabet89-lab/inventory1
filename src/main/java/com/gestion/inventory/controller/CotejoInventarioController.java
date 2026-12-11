package com.gestion.inventory.controller;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.domain.Categoria;
import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.repository.CategoriaRepository;
import com.gestion.inventory.repository.MovementsRepository;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.sevice.StockSyncService;

@RestController
@RequestMapping("/api/cotejo")
@CrossOrigin(origins = "*")
public class CotejoInventarioController {

    @Autowired ProductRepository productos;
    @Autowired CategoriaRepository categorias;
    @Autowired MovementsRepository movimientos;
    @Autowired StockSyncService stockSync;

    @PostMapping("/ajustar")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> ajustar(@RequestBody Map<String, Object> body) {
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
        if (items == null || items.isEmpty()) return error("No hay productos para ajustar");
        String responsable = texto(body.get("responsable"));
        String motivo = texto(body.get("motivo"));
        List<Map<String, Object>> aplicados = new ArrayList<>();
        for (Map<String, Object> it : items) {
            Long id = numero(it.get("productoId"));
            Integer fisico = entero(it.get("conteoFisico"));
            if (id == null || fisico == null) continue;
            if (fisico < 0) return error("El conteo físico no puede ser negativo");
            Product p = productos.findById(id).orElse(null);
            if (p == null) continue;
            int sistema = p.getUnidad() == null ? 0 : p.getUnidad();
            int dif = fisico - sistema;
            if (dif == 0) continue;
            p.setUnidad(fisico);
            productos.save(p);
            stockSync.desdeProducto(p);
            registrar(p, dif, responsable,
                    "Cotejo de inventario: sistema " + sistema + ", físico " + fisico
                            + (motivo.isEmpty() ? "" : ". " + motivo));
            aplicados.add(Map.of("productoId", id, "articulo", p.getArticulo(), "sistema", sistema,
                    "fisico", fisico, "diferencia", dif));
        }
        return ResponseEntity.ok(Map.of("ajustados", aplicados.size(), "detalle", aplicados));
    }

    @PostMapping("/nuevo-producto")
    @Transactional
    public ResponseEntity<?> nuevo(@RequestBody Map<String, Object> body) {
        String nombre = texto(body.get("articulo"));
        if (nombre.isEmpty()) return error("El nombre del artículo es obligatorio");
        if (productos.findFirstByArticuloIgnoreCase(nombre).isPresent())
            return error("El producto \"" + nombre + "\" ya existe. Ajusta su cantidad en el cotejo.");
        Integer cantidad = entero(body.get("cantidad"));
        if (cantidad == null || cantidad < 0) return error("La cantidad contada es obligatoria");
        Categoria cat = null;
        Long catId = numero(body.get("categoriaId"));
        if (catId != null) cat = categorias.findById(catId).orElse(null);
        String catNombre = texto(body.get("categoriaNombre"));
        if (cat == null && !catNombre.isEmpty()) {
            cat = categorias.findFirstByNombreIgnoreCase(catNombre).orElseGet(() -> {
                Categoria c = new Categoria();
                c.setNombre(catNombre);
                return categorias.save(c);
            });
        }
        if (cat == null) return error("Elige o escribe la categoría");
        Product p = new Product();
        p.setArticulo(nombre);
        String desc = texto(body.get("descripcion"));
        p.setDescripcion(desc.isEmpty() ? nombre : desc);
        p.setMarca(texto(body.get("marca")));
        p.setModelo(texto(body.get("modelo")));
        String tipo = texto(body.get("tipoProducto"));
        p.setTipoProducto(tipo.isEmpty() ? cat.getNombre() : tipo);
        p.setUnidad(cantidad);
        p.setPrecio(BigDecimal.ZERO);
        p.setCategoria(cat);
        Long um = numero(body.get("unidadMedidaId"));
        if (um != null) {
            var u = new com.gestion.inventory.domain.UnidadMedida();
            u.setIdUnidad(um);
            p.setUnidadMedida(u);
        }
        p = productos.save(p);
        stockSync.desdeProducto(p);
        if (cantidad > 0)
            registrar(p, cantidad, texto(body.get("responsable")), "Cotejo de inventario: artículo no registrado, alta por conteo físico");
        return ResponseEntity.ok(p);
    }

    @GetMapping("/historial")
    public List<Movements> historial() {
        List<Movements> out = new ArrayList<>();
        for (Movements m : movimientos.findAll()) if ("AJUSTE".equals(m.getTipo())) out.add(m);
        out.sort((a, b) -> b.getFecha().compareTo(a.getFecha()));
        return out;
    }

    private void registrar(Product p, int dif, String responsable, String obs) {
        Movements m = new Movements();
        m.setProduct(p);
        m.setCantidad(dif);
        m.setTipo("AJUSTE");
        m.setResponsable(responsable);
        m.setObservaciones(obs);
        movimientos.save(m);
    }

    private static String texto(Object o) { return o == null ? "" : o.toString().trim(); }
    private static Long numero(Object o) {
        try { return o == null || o.toString().isBlank() ? null : Long.valueOf(o.toString().trim().split("\\.")[0]); } catch (Exception e) { return null; }
    }
    private static Integer entero(Object o) {
        try { return o == null || o.toString().isBlank() ? null : Integer.valueOf(o.toString().trim().split("\\.")[0]); } catch (Exception e) { return null; }
    }
    private static ResponseEntity<?> error(String msg) { return ResponseEntity.badRequest().body(Map.of("message", msg)); }
}
