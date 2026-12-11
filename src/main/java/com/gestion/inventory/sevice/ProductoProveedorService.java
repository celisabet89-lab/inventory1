package com.gestion.inventory.sevice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.Proveedor;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.repository.ProveedorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ProductoProveedorService {

    private static final long FACTOR = 100000L;
    private static final TypeReference<List<Map<String, Object>>> TIPO = new TypeReference<>() {};
    @Autowired
    ProductRepository productos;
    @Autowired
    ProveedorRepository proveedores;
    @Autowired
    HistorialPrecioService historial;
    private final ObjectMapper mapper = new ObjectMapper();

    public static long idSintetico(Long productoId, Long proveedorId) {
        return productoId * FACTOR + proveedorId;
    }

    private List<Map<String, Object>> leer(Product p) {
        String json = p.getProveedoresJson();
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return new ArrayList<>(mapper.readValue(json, TIPO));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private void escribir(Product p, List<Map<String, Object>> lista) {
        try {
            p.setProveedoresJson(mapper.writeValueAsString(lista));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar los proveedores del producto.", e);
        }
        productos.save(p);
    }

    private static Long aLong(Object o) {
        return o == null || o.toString().isBlank() ? null : Long.valueOf(o.toString());
    }

    private Map<String, Object> aFila(Product p, Map<String, Object> e) {
        Long proveedorId = aLong(e.get("proveedorId"));
        Map<String, Object> prod = new LinkedHashMap<>();
        prod.put("idProducto", p.getIdProducto());
        prod.put("articulo", p.getArticulo());
        Map<String, Object> prov = new LinkedHashMap<>();
        prov.put("idProveedor", proveedorId);
        Optional<Proveedor> pr = proveedorId == null ? Optional.empty() : proveedores.findById(proveedorId);
        pr.ifPresent(x -> {
            prov.put("empresa", x.getEmpresa());
            prov.put("contacto", x.getContacto());
            prov.put("telefono", x.getTelefono());
            prov.put("email", x.getEmail());
            prov.put("estado", x.getEstado());
        });
        Map<String, Object> fila = new LinkedHashMap<>();
        fila.put("id", idSintetico(p.getIdProducto(), proveedorId));
        fila.put("producto", prod);
        fila.put("proveedor", prov);
        fila.put("precioCompra", e.get("precioCompra"));
        fila.put("actualizado", e.get("actualizado"));
        return fila;
    }

    public List<Map<String, Object>> listar(Long productoId, Long proveedorId) {
        List<Product> base = productoId != null
                ? productos.findById(productoId).map(List::of).orElse(List.of())
                : productos.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Product p : base) {
            for (Map<String, Object> e : leer(p)) {
                if (proveedorId != null && !proveedorId.equals(aLong(e.get("proveedorId")))) continue;
                out.add(aFila(p, e));
            }
        }
        return out;
    }

    public Map<String, Object> guardar(Long productoId, Long proveedorId, BigDecimal precio) {
        Product p = productos.findById(productoId)
                .orElseThrow(() -> new com.gestion.inventory.exception.ValidacionException("Producto no encontrado."));
        Proveedor pr = proveedores.findById(proveedorId)
                .orElseThrow(() -> new com.gestion.inventory.exception.ValidacionException("Proveedor no encontrado."));
        List<Map<String, Object>> lista = leer(p);
        Map<String, Object> entrada = null;
        for (Map<String, Object> e : lista) {
            if (proveedorId.equals(aLong(e.get("proveedorId")))) { entrada = e; break; }
        }
        BigDecimal anterior = null;
        if (entrada == null) {
            entrada = new LinkedHashMap<>();
            entrada.put("proveedorId", proveedorId);
            lista.add(entrada);
        } else if (entrada.get("precioCompra") != null) {
            anterior = new BigDecimal(entrada.get("precioCompra").toString());
        }
        entrada.put("precioCompra", precio);
        entrada.put("actualizado", LocalDateTime.now().toString());
        escribir(p, lista);
        historial.registrar(p, pr, "COSTO", anterior, precio);
        return aFila(p, entrada);
    }

    public boolean eliminar(Long id) {
        Long productoId = id / FACTOR;
        Long proveedorId = id % FACTOR;
        Optional<Product> op = productos.findById(productoId);
        if (op.isEmpty()) return false;
        Product p = op.get();
        List<Map<String, Object>> lista = leer(p);
        boolean quitado = lista.removeIf(e -> proveedorId.equals(aLong(e.get("proveedorId"))));
        if (quitado) escribir(p, lista);
        return quitado;
    }

    public Double precioCompra(Long productoId, Long proveedorId) {
        if (productoId == null || proveedorId == null) return null;
        return productos.findById(productoId).flatMap(p -> leer(p).stream()
                .filter(e -> proveedorId.equals(aLong(e.get("proveedorId"))))
                .map(e -> e.get("precioCompra"))
                .filter(v -> v != null)
                .findFirst()
                .map(v -> Double.valueOf(v.toString()))).orElse(null);
    }
}
