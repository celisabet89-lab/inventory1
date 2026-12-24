package com.gestion.inventory.controller;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.Proveedor;
import com.gestion.inventory.domain.dtorecust.MovementsRequest;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.repository.ProveedorRepository;
import com.gestion.inventory.sevice.ProductoProveedorService;
import com.gestion.inventory.useCase.movements.CreateMovements;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pedido-proveedor")
@CrossOrigin(origins = "*")
public class PedidoProveedorController {

    private static final Object LOCK = new Object();
    private static final TypeReference<List<Map<String, Object>>> LISTA = new TypeReference<>() {};

    @Autowired ProveedorRepository proveedores;
    @Autowired ProductRepository productos;
    @Autowired CreateMovements createMovements;
    @Autowired ProductoProveedorService precios;
    @Autowired ObjectMapper mapper;


    private List<Map<String, Object>> leer(Proveedor p) {
        String json = p.getPedidosJson();
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return mapper.readValue(json, LISTA);
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private void guardar(Proveedor p, List<Map<String, Object>> pedidos) {
        try {
            p.setPedidosJson(mapper.writeValueAsString(pedidos));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar el pedido.", e);
        }
        proveedores.save(p);
    }

    private long siguienteId() {
        long max = 0;
        for (Proveedor p : proveedores.findAll()) {
            for (Map<String, Object> ped : leer(p)) {
                max = Math.max(max, num(ped.get("id")).longValue());
            }
        }
        return max + 1;
    }

    private static Number num(Object o) {
        if (o instanceof Number n) return n;
        if (o == null || String.valueOf(o).isBlank()) return 0;
        return Double.parseDouble(String.valueOf(o));
    }

    private static BigDecimal dec(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        return new BigDecimal(String.valueOf(o));
    }

    private record Hallado(Proveedor proveedor, List<Map<String, Object>> lista, Map<String, Object> pedido) {}

    private Hallado buscar(Long id) {
        for (Proveedor p : proveedores.findAll()) {
            List<Map<String, Object>> lista = leer(p);
            for (Map<String, Object> ped : lista) {
                if (num(ped.get("id")).longValue() == id) return new Hallado(p, lista, ped);
            }
        }
        return null;
    }

    private Map<String, Object> vista(Proveedor prov, Map<String, Object> ped) {
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", ped.get("id"));
        v.put("proveedor", prov);
        v.put("fecha", ped.get("fecha"));
        v.put("estado", ped.get("estado"));
        v.put("creadoPor", ped.get("creadoPor"));
        v.put("fechaEnvio", ped.get("fechaEnvio"));
        v.put("fechaRecepcion", ped.get("fechaRecepcion"));
        v.put("recibidoPor", ped.get("recibidoPor"));
        v.put("registradoCompra", Boolean.TRUE.equals(ped.get("registradoCompra")));
        v.put("fechaCompra", ped.get("fechaCompra"));
        v.put("observaciones", ped.get("observaciones"));
        List<Map<String, Object>> items = new ArrayList<>();
        Object raw = ped.get("items");
        if (raw instanceof List<?> lst) {
            for (Object o : lst) {
                @SuppressWarnings("unchecked")
                Map<String, Object> it = (Map<String, Object>) o;
                Map<String, Object> iv = new LinkedHashMap<>();
                iv.put("id", it.get("id"));
                Product prod = it.get("productoId") == null ? null
                        : productos.findById(num(it.get("productoId")).longValue()).orElse(null);
                iv.put("product", prod);
                iv.put("cantidadSolicitada", it.get("cantidadSolicitada"));
                iv.put("cantidadRecibida", it.get("cantidadRecibida"));
                iv.put("precioCompra", it.get("precioCompra"));
                items.add(iv);
            }
        }
        v.put("items", items);
        return v;
    }


    @GetMapping
    public List<Map<String, Object>> listar(@RequestParam(required = false) String estado) {
        String filtro = (estado == null || estado.isBlank()) ? null : estado.trim().toUpperCase();
        List<Map<String, Object>> salida = new ArrayList<>();
        for (Proveedor p : proveedores.findAll()) {
            for (Map<String, Object> ped : leer(p)) {
                if (filtro == null || filtro.equals(ped.get("estado"))) salida.add(vista(p, ped));
            }
        }
        salida.sort(Comparator.comparing((Map<String, Object> m) -> String.valueOf(m.get("fecha"))).reversed());
        return salida;
    }

    @PostMapping
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> crear(@RequestBody Map<String, Object> body) {
        Map<String, Object> pv = body.get("proveedor") instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
        if (pv == null || pv.get("idProveedor") == null)
            return error("Elige un proveedor para el pedido.");
        Long provId = num(pv.get("idProveedor")).longValue();
        Proveedor prov = proveedores.findById(provId).orElse(null);
        if (prov == null) return error("Proveedor no encontrado.");
        List<Map<String, Object>> entrada = body.get("items") instanceof List<?> l ? (List<Map<String, Object>>) l : null;
        if (entrada == null || entrada.isEmpty())
            return error("Agrega al menos un producto al pedido.");

        List<Map<String, Object>> items = new ArrayList<>();
        int n = 1;
        for (Map<String, Object> in : entrada) {
            Map<String, Object> pr = in.get("product") instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
            if (pr == null || pr.get("idProducto") == null)
                return error("Hay un producto sin identificar en el pedido.");
            Long prodId = num(pr.get("idProducto")).longValue();
            Product prod = productos.findById(prodId).orElse(null);
            if (prod == null) return error("Producto no encontrado: " + prodId);
            int cant = num(in.get("cantidadSolicitada")).intValue();
            if (cant <= 0)
                return error("La cantidad a pedir de \"" + prod.getArticulo() + "\" debe ser mayor a cero.");
            BigDecimal precio = dec(in.get("precioCompra"));
            if (precio == null) {
                Double sugerido = precios.precioCompra(prodId, provId);
                if (sugerido != null) precio = BigDecimal.valueOf(sugerido);
            }
            Map<String, Object> it = new LinkedHashMap<>();
            it.put("id", n++);
            it.put("productoId", prodId);
            it.put("cantidadSolicitada", cant);
            it.put("cantidadRecibida", 0);
            it.put("precioCompra", precio);
            items.add(it);
        }

        synchronized (LOCK) {
            Map<String, Object> ped = new LinkedHashMap<>();
            ped.put("id", siguienteId());
            ped.put("fecha", LocalDateTime.now().toString());
            ped.put("estado", "PENDIENTE");
            ped.put("creadoPor", body.get("creadoPor"));
            ped.put("fechaEnvio", null);
            ped.put("fechaRecepcion", null);
            ped.put("recibidoPor", null);
            ped.put("observaciones", body.get("observaciones"));
            ped.put("items", items);
            List<Map<String, Object>> lista = leer(prov);
            lista.add(ped);
            guardar(prov, lista);
            return ResponseEntity.ok(vista(prov, ped));
        }
    }

    @PutMapping("/{id}/enviar")
    @Transactional
    public ResponseEntity<?> enviar(@PathVariable Long id) {
        synchronized (LOCK) {
            Hallado h = buscar(id);
            if (h == null) return error("Pedido no encontrado.");
            if (!"PENDIENTE".equals(h.pedido().get("estado")))
                return error("Solo un pedido pendiente puede marcarse por entregar.");
            h.pedido().put("estado", "POR_ENTREGAR");
            h.pedido().put("fechaEnvio", LocalDateTime.now().toString());
            guardar(h.proveedor(), h.lista());
            return ResponseEntity.ok(vista(h.proveedor(), h.pedido()));
        }
    }
    @PutMapping("/{id}/recibir")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> recibir(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        synchronized (LOCK) {
            Hallado h = buscar(id);
            if (h == null) return error("Pedido no encontrado.");
            Map<String, Object> p = h.pedido();
            if ("ENTREGADO".equals(p.get("estado"))) return error("Este pedido ya fue recibido.");
            if ("CANCELADO".equals(p.get("estado"))) return error("Un pedido cancelado no puede recibirse.");

            String quien = body.get("recibidoPor") == null ? "Sistema" : String.valueOf(body.get("recibidoPor"));
            List<Map<String, Object>> recibidos = body.get("items") instanceof List<?> l
                    ? (List<Map<String, Object>>) l : null;
            List<Map<String, Object>> items = (List<Map<String, Object>>) p.get("items");

            int[] cants = new int[items.size()];
            BigDecimal[] precs = new BigDecimal[items.size()];
            int total = 0;
            for (int i = 0; i < items.size(); i++) {
                Map<String, Object> it = items.get(i);
                int cant = num(it.get("cantidadSolicitada")).intValue();
                BigDecimal precio = dec(it.get("precioCompra"));
                if (recibidos != null) {
                    for (Map<String, Object> r : recibidos) {
                        if (r.get("id") != null && num(r.get("id")).longValue() == num(it.get("id")).longValue()) {
                            if (r.get("cantidadRecibida") != null)
                                cant = (int) Double.parseDouble(String.valueOf(r.get("cantidadRecibida")));
                            BigDecimal nuevo = dec(r.get("precioCompra"));
                            if (nuevo != null) precio = nuevo;
                        }
                    }
                }
                if (cant < 0) return error("La cantidad recibida no puede ser negativa.");
                cants[i] = cant;
                precs[i] = precio;
                total += cant;
            }
            if (total == 0) return error("Indica al menos una cantidad recibida mayor a cero.");

            for (int i = 0; i < items.size(); i++) {
                Map<String, Object> it = items.get(i);
                it.put("cantidadRecibida", cants[i]);
                it.put("precioCompra", precs[i]);
            }
            p.put("registradoCompra", false);
            p.put("estado", "ENTREGADO");
            p.put("fechaRecepcion", LocalDateTime.now().toString());
            p.put("recibidoPor", quien);
            guardar(h.proveedor(), h.lista());
            return ResponseEntity.ok(vista(h.proveedor(), p));
        }
    }

    @PutMapping("/{id}/registrar-compra")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> registrarCompra(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        synchronized (LOCK) {
            Hallado h = buscar(id);
            if (h == null) return error("Pedido no encontrado.");
            Map<String, Object> p = h.pedido();
            if (!"ENTREGADO".equals(p.get("estado"))) return error("Primero confirma la llegada del pedido.");
            if (Boolean.TRUE.equals(p.get("registradoCompra"))) return error("Este pedido ya fue registrado en compras.");
            String quien = body.get("responsable") == null ? "Sistema" : String.valueOf(body.get("responsable"));
            String empresa = h.proveedor().getEmpresa();
            List<Map<String, Object>> items = (List<Map<String, Object>>) p.get("items");
            for (Map<String, Object> it : items) {
                int cant = num(it.get("cantidadRecibida")).intValue();
                if (cant <= 0) continue;
                BigDecimal precio = dec(it.get("precioCompra"));
                MovementsRequest m = new MovementsRequest();
                m.setIdProducto(num(it.get("productoId")).longValue());
                m.setCantidad(cant);
                m.setTipo("ENTRADA");
                m.setResponsable(quien);
                m.setObservaciones("Compra por pedido #" + p.get("id") + " (" + empresa + ")");
                m.setCodigo("PED-" + p.get("id"));
                if (precio != null) m.setTotal(precio.multiply(BigDecimal.valueOf(cant)));
                createMovements.execute(m);
            }
            p.put("registradoCompra", true);
            p.put("fechaCompra", LocalDateTime.now().toString());
            guardar(h.proveedor(), h.lista());
            return ResponseEntity.ok(vista(h.proveedor(), p));
        }
    }

    @PutMapping("/{id}/cancelar")
    @Transactional
    public ResponseEntity<?> cancelar(@PathVariable Long id) {
        synchronized (LOCK) {
            Hallado h = buscar(id);
            if (h == null) return error("Pedido no encontrado.");
            if ("ENTREGADO".equals(h.pedido().get("estado")))
                return error("Un pedido ya recibido no puede cancelarse.");
            h.pedido().put("estado", "CANCELADO");
            guardar(h.proveedor(), h.lista());
            return ResponseEntity.ok(vista(h.proveedor(), h.pedido()));
        }
    }

    private ResponseEntity<?> error(String msg) {
        return ResponseEntity.badRequest().body(Map.of("message", msg, "mensaje", msg));
    }
}
