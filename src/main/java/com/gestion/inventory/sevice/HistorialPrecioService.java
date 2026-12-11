package com.gestion.inventory.sevice;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.Proveedor;
import com.gestion.inventory.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class HistorialPrecioService {

    private static final int MAX_POR_PRODUCTO = 300;
    private static final TypeReference<List<Map<String, Object>>> TIPO = new TypeReference<>() {};

    private final ProductRepository productos;
    private final ObjectMapper mapper = new ObjectMapper();

    private String usuarioActual() {
        try {
            Object u = RequestContextHolder.currentRequestAttributes()
                    .getAttribute("usuario", RequestAttributes.SCOPE_REQUEST);
            return u != null ? u.toString() : null;
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private List<Map<String, Object>> leer(Product p) {
        String json = p.getHistorialPreciosJson();
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return new ArrayList<>(mapper.readValue(json, TIPO));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    public void registrar(Product producto, Proveedor proveedor, String tipo, BigDecimal anterior, BigDecimal nuevo) {
        if (producto == null || nuevo == null) return;
        if (anterior != null && anterior.compareTo(nuevo) == 0) return;
        List<Map<String, Object>> lista = leer(producto);
        Map<String, Object> h = new LinkedHashMap<>();
        h.put("tipo", tipo);
        if (proveedor != null) {
            h.put("proveedorId", proveedor.getIdProveedor());
            h.put("proveedorEmpresa", proveedor.getEmpresa());
        }
        h.put("precioAnterior", anterior);
        h.put("precioNuevo", nuevo);
        h.put("fecha", LocalDateTime.now().toString());
        h.put("usuario", usuarioActual());
        lista.add(h);
        if (lista.size() > MAX_POR_PRODUCTO) lista = new ArrayList<>(lista.subList(lista.size() - MAX_POR_PRODUCTO, lista.size()));
        try {
            producto.setHistorialPreciosJson(mapper.writeValueAsString(lista));
        } catch (Exception e) {
            return;
        }
        productos.save(producto);
    }

    public List<Map<String, Object>> listar(Long productoId) {
        List<Product> base = productoId != null
                ? productos.findById(productoId).map(List::of).orElse(List.of())
                : productos.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (Product p : base) {
            List<Map<String, Object>> lista = leer(p);
            for (int i = 0; i < lista.size(); i++) {
                Map<String, Object> e = lista.get(i);
                Map<String, Object> prod = new LinkedHashMap<>();
                prod.put("idProducto", p.getIdProducto());
                prod.put("articulo", p.getArticulo());
                Map<String, Object> fila = new LinkedHashMap<>();
                fila.put("id", p.getIdProducto() * 100000L + i);
                fila.put("producto", prod);
                if (e.get("proveedorId") != null) {
                    Map<String, Object> prov = new LinkedHashMap<>();
                    prov.put("idProveedor", e.get("proveedorId"));
                    prov.put("empresa", e.get("proveedorEmpresa"));
                    fila.put("proveedor", prov);
                } else {
                    fila.put("proveedor", null);
                }
                fila.put("tipo", e.get("tipo"));
                fila.put("precioAnterior", e.get("precioAnterior"));
                fila.put("precioNuevo", e.get("precioNuevo"));
                fila.put("fecha", e.get("fecha"));
                fila.put("usuario", e.get("usuario"));
                out.add(fila);
            }
        }
        out.sort(Comparator.comparing((Map<String, Object> m) -> String.valueOf(m.get("fecha"))).reversed());
        return out;
    }
}
