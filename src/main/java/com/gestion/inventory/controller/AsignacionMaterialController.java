package com.gestion.inventory.controller;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import com.gestion.inventory.domain.AsignacionMaterial;
import com.gestion.inventory.domain.ClienteOnu;
import com.gestion.inventory.domain.DevolucionMaterial;
import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.UsoMaterial;
import com.gestion.inventory.repository.ClienteOnuRepository;
import com.gestion.inventory.repository.MovementsRepository;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.repository.AsignacionMaterialRepository;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.sevice.StockSyncService;

@RestController
@RequestMapping("/api/materiales-tecnico")
@CrossOrigin(origins = "*")
public class AsignacionMaterialController {

    static final long ID_BASE = 100000L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    @Autowired AsignacionMaterialRepository repo;
    @Autowired ProductRepository productos;
    @Autowired StockSyncService stockSync;
    @Autowired ClienteOnuRepository clientes;
    @Autowired MovementsRepository movimientos;

    @GetMapping
    public List<AsignacionMaterial> getAll(@RequestParam(required = false) Long tecnicoId) {
        return tecnicoId == null ? repo.findAllByOrderByFechaDesc() : repo.findByTecnicoIdOrderByFechaDesc(tecnicoId);
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> asignar(@RequestBody Map<String, Object> body) {
        Long tecnicoId = numero(body.get("tecnicoId"));
        Long productoId = numero(body.get("productoId"));
        Long cant = numero(body.get("cantidad"));
        String tecnicoNombre = texto(body.get("tecnicoNombre"));
        if (tecnicoId == null || tecnicoNombre.isEmpty()) return error("Seleccione el técnico");
        if (productoId == null) return error("Seleccione el material");
        if (cant == null || cant <= 0) return error("La cantidad debe ser mayor a 0");

        Product p = productos.findById(productoId).orElse(null);
        if (p == null) return error("Material no encontrado");
        int disponible = p.getUnidad() == null ? 0 : p.getUnidad();
        if (cant > disponible)
            return error("Stock insuficiente de " + p.getArticulo() + ": hay " + disponible + " y se piden " + cant);

        p.setUnidad(disponible - cant.intValue());
        productos.save(p);
        stockSync.desdeProducto(p);

        AsignacionMaterial a = new AsignacionMaterial();
        a.setTecnicoId(tecnicoId);
        a.setTecnicoNombre(tecnicoNombre);
        a.setProducto(p);
        a.setCantidad(cant.intValue());
        a.setDestino(texto(body.get("destino")));
        a.setAsignadoPor(texto(body.get("asignadoPor")));
        a.setCargoAsignador(texto(body.get("cargoAsignador")));
        a.setEstado("ASIGNADO");
        a.setBitacora(linea("Entrega de " + cant + " a " + tecnicoNombre));
        AsignacionMaterial guardada = repo.save(a);
        mov(p, cant.intValue(), "ENTREGA_TECNICO", texto(body.get("asignadoPor")),
                "Entrega a " + tecnicoNombre + (a.getDestino().isEmpty() ? "" : " · " + a.getDestino()));
        return ResponseEntity.ok(guardada);
    }

    @PutMapping("/{id}/confirmar")
    @Transactional
    public ResponseEntity<?> confirmar(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        AsignacionMaterial a = repo.findById(id).orElse(null);
        if (a == null) return error("Asignación no encontrada");
        if (a.getFechaConfirmacion() != null) return error("La recepción ya fue confirmada");
        String quien = body == null ? "" : texto(body.get("confirmadoPor"));
        if (quien.isEmpty()) quien = a.getTecnicoNombre();
        a.setFechaConfirmacion(LocalDateTime.now());
        a.setConfirmadoPor(quien);
        agregar(a, "Recepción confirmada por " + quien);
        return ResponseEntity.ok(repo.save(a));
    }

    @PutMapping("/{id}/uso")
    @Transactional
    public ResponseEntity<?> uso(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        AsignacionMaterial a = repo.findById(id).orElse(null);
        if (a == null) return error("Asignación no encontrada");
        Long cant = numero(body.get("cantidad"));
        if (cant == null || cant <= 0) return error("La cantidad debe ser mayor a 0");
        if (cant > a.getPendiente()) return error("El técnico solo tiene " + a.getPendiente() + " pendiente(s)");
        String tipo = texto(body.get("tipo")).toUpperCase();
        if (!tipo.equals("INSTALACION") && !tipo.equals("MANTENIMIENTO") && !tipo.equals("OTROS"))
            return error("Indique si es Instalación, Mantenimiento u Otros");
        boolean otros = tipo.equals("OTROS");
        String zona = texto(body.get("zona"));
        ClienteOnu c = null;
        if (otros) {
            if (zona.isEmpty()) return error("Indique la zona donde se usó el material");
        } else {
            Long clienteId = numero(body.get("clienteId"));
            if (clienteId == null) return error("Seleccione el cliente");
            c = clientes.findById(clienteId).orElse(null);
            if (c == null) return error("Cliente no encontrado");
        }
        String etiqueta = tipo.equals("INSTALACION") ? "Instalación" : otros ? "Otros" : "Mantenimiento";
        String destino = otros ? "zona " + zona : "cliente " + c.getNombre();

        a.setCantidadUsada(a.getCantidadUsada() + cant.intValue());
        String detalle = texto(body.get("detalle"));
        agregar(a, "Usado " + cant + " · " + etiqueta
                + " · " + (otros ? "Zona " + zona : c.getNombre()) + (detalle.isEmpty() ? "" : " · " + detalle));

        UsoMaterial u = new UsoMaterial();
        u.setAsignacionId(a.getId());
        u.setTecnicoId(a.getTecnicoId());
        u.setTecnicoNombre(a.getTecnicoNombre());
        if (a.getProducto() != null) {
            u.setProductoId(a.getProducto().getIdProducto());
            u.setProducto(a.getProducto().getArticulo());
        }
        u.setCantidad(cant.intValue());
        u.setTipo(tipo);
        if (c != null) {
            u.setClienteId(c.getId());
            u.setClienteNombre(c.getNombre());
            u.setClienteCi(c.getCi());
            u.setClienteContrato(c.getNumeroContrato());
        }
        u.setZona(otros ? zona : null);
        u.setDetalle(detalle);
        List<UsoMaterial> lu = a.getUsos();
        u.setId(a.getId() * ID_BASE + lu.size() + 1);
        u.setFechaHora(LocalDateTime.now());
        lu.add(u);
        a.setUsos(lu);

        mov(a.getProducto(), cant.intValue(), "USO_TECNICO", a.getTecnicoNombre(), etiqueta + " · " + destino);
        return ResponseEntity.ok(repo.save(cerrarSiCorresponde(a)));
    }

    @PostMapping("/consumo-directo")
    @Transactional
    public ResponseEntity<?> consumoDirecto(@RequestBody Map<String, Object> body) {
        Long productoId = numero(body.get("productoId"));
        Long cant = numero(body.get("cantidad"));
        String tipo = texto(body.get("tipo")).toUpperCase();
        Long clienteId = numero(body.get("clienteId"));
        if (productoId == null) return error("Seleccione el material");
        if (cant == null || cant <= 0) return error("La cantidad debe ser mayor a 0");
        boolean oficina = tipo.equals("OFICINA");
        if (!oficina && !tipo.equals("INSTALACION") && !tipo.equals("MANTENIMIENTO")) return error("Indique si es instalación, mantenimiento u oficina");
        ClienteOnu c = null;
        if (!oficina) {
            if (clienteId == null) return error("Seleccione el cliente");
            c = clientes.findById(clienteId).orElse(null);
            if (c == null) return error("Cliente no encontrado");
        } else if (texto(body.get("responsable")).isEmpty()) {
            return error("Falta el usuario que registra la salida");
        }
        Product p = productos.findById(productoId).orElse(null);
        if (p == null) return error("Material no encontrado");
        int disponible = p.getUnidad() == null ? 0 : p.getUnidad();
        if (cant > disponible)
            return error("Stock insuficiente de " + p.getArticulo() + ": hay " + disponible + " y se piden " + cant);

        p.setUnidad(disponible - cant.intValue());
        productos.save(p);
        stockSync.desdeProducto(p);

        String detalle = texto(body.get("detalle"));
        if (oficina) {
            mov(p, cant.intValue(), "CONSUMO_OFICINA", texto(body.get("responsable")),
                    "Salida para oficina (sin técnico ni cliente)" + (detalle.isEmpty() ? "" : " · " + detalle));
            return ResponseEntity.ok(Map.of("mensaje", "Salida para oficina registrada", "stock", p.getUnidad()));
        }
        mov(p, cant.intValue(), "INSTALACION".equals(tipo) ? "CONSUMO_INSTALACION" : "CONSUMO_MANTENIMIENTO",
                texto(body.get("responsable")),
                "Retiro directo del almacén principal · " + ("INSTALACION".equals(tipo) ? "Instalación" : "Mantenimiento")
                        + " · cliente " + c.getNombre() + (detalle.isEmpty() ? "" : " · " + detalle));
        return ResponseEntity.ok(Map.of("mensaje", "Material retirado", "stock", p.getUnidad()));
    }
    @PutMapping("/{id}/devolver")
    @Transactional
    public ResponseEntity<?> devolver(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        AsignacionMaterial a = repo.findById(id).orElse(null);
        if (a == null) return error("Asignación no encontrada");
        Long cant = numero(body.get("cantidad"));
        if (cant == null || cant <= 0) return error("La cantidad debe ser mayor a 0");
        if (cant > a.getPendiente()) return error("El técnico solo tiene " + a.getPendiente() + " pendiente(s)");

        String detalle = texto(body.get("detalle"));
        a.setCantidadPorValidar(nz(a.getCantidadPorValidar()) + cant.intValue());
        agregar(a, "Devolución solicitada " + cant + " (por validar)" + (detalle.isEmpty() ? "" : " · " + detalle));

        DevolucionMaterial d = new DevolucionMaterial();
        d.setAsignacionId(a.getId());
        d.setTecnicoId(a.getTecnicoId());
        d.setTecnicoNombre(a.getTecnicoNombre());
        if (a.getProducto() != null) {
            d.setProductoId(a.getProducto().getIdProducto());
            d.setProducto(a.getProducto().getArticulo());
        }
        d.setCantidad(cant.intValue());
        d.setEstado("PENDIENTE");
        String quien = texto(body.get("devueltoPor"));
        d.setDevueltoPor(quien.isEmpty() ? a.getTecnicoNombre() : quien);
        d.setMotivo(detalle);
        List<DevolucionMaterial> ld = a.getDevoluciones();
        d.setId(a.getId() * ID_BASE + ld.size() + 1);
        d.setFechaDevolucion(LocalDateTime.now());
        ld.add(d);
        a.setDevoluciones(ld);
        return ResponseEntity.ok(repo.save(a));
    }

    @GetMapping("/devoluciones")
    public List<DevolucionMaterial> listarDevoluciones(@RequestParam(required = false) Long tecnicoId,
                                                       @RequestParam(required = false) String estado) {
        List<AsignacionMaterial> asig = tecnicoId == null
                ? repo.findAllByOrderByFechaDesc() : repo.findByTecnicoIdOrderByFechaDesc(tecnicoId);
        List<DevolucionMaterial> l = new ArrayList<>();
        for (AsignacionMaterial x : asig) l.addAll(x.getDevoluciones());
        l.sort(Comparator.comparing(DevolucionMaterial::getFechaDevolucion,
                Comparator.nullsLast(Comparator.reverseOrder())));
        if (estado == null || estado.isBlank()) return l;
        String e = estado.trim().toUpperCase();
        return l.stream().filter(d -> e.equals(d.getEstado())).collect(java.util.stream.Collectors.toList());
    }
    @PutMapping("/devolucion/{id}/validar")
    @Transactional
    public ResponseEntity<?> validar(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        AsignacionMaterial a = repo.findById(id / ID_BASE).orElse(null);
        if (a == null) return error("Devolución no encontrada");
        List<DevolucionMaterial> ld = a.getDevoluciones();
        DevolucionMaterial d = ld.stream().filter(x -> id.equals(x.getId())).findFirst().orElse(null);
        if (d == null) return error("Devolución no encontrada");
        if (!"PENDIENTE".equals(d.getEstado())) return error("La devolución ya fue resuelta");
        String quien = body == null ? "" : texto(body.get("validadoPor"));

        Product p = a.getProducto();
        if (p != null) {
            p.setUnidad((p.getUnidad() == null ? 0 : p.getUnidad()) + d.getCantidad());
            productos.save(p);
            stockSync.desdeProducto(p);
        }
        a.setCantidadPorValidar(Math.max(0, nz(a.getCantidadPorValidar()) - d.getCantidad()));
        a.setCantidadDevuelta(nz(a.getCantidadDevuelta()) + d.getCantidad());
        agregar(a, "Devolución de " + d.getCantidad() + " validada por " + quien);
        d.setEstado("CONFIRMADA");
        d.setValidadoPor(quien);
        d.setFechaValidacion(LocalDateTime.now());
        a.setDevoluciones(ld);
        mov(p, d.getCantidad(), "DEVOLUCION_TECNICO", quien,
                "Devuelto por " + a.getTecnicoNombre() + " · validado por " + quien);
        repo.save(cerrarSiCorresponde(a));
        return ResponseEntity.ok(d);
    }
    @PutMapping("/devolucion/{id}/rechazar")
    @Transactional
    public ResponseEntity<?> rechazar(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> body) {
        AsignacionMaterial a = repo.findById(id / ID_BASE).orElse(null);
        if (a == null) return error("Devolución no encontrada");
        List<DevolucionMaterial> ld = a.getDevoluciones();
        DevolucionMaterial d = ld.stream().filter(x -> id.equals(x.getId())).findFirst().orElse(null);
        if (d == null) return error("Devolución no encontrada");
        if (!"PENDIENTE".equals(d.getEstado())) return error("La devolución ya fue resuelta");
        String quien = body == null ? "" : texto(body.get("validadoPor"));
        String motivo = body == null ? "" : texto(body.get("motivo"));

        a.setCantidadPorValidar(Math.max(0, nz(a.getCantidadPorValidar()) - d.getCantidad()));
        agregar(a, "Devolución de " + d.getCantidad() + " rechazada por " + quien + (motivo.isEmpty() ? "" : " · " + motivo));
        d.setEstado("RECHAZADA");
        d.setValidadoPor(quien);
        d.setFechaValidacion(LocalDateTime.now());
        if (!motivo.isEmpty()) d.setMotivo((d.getMotivo() == null || d.getMotivo().isEmpty() ? "" : d.getMotivo() + " | ") + "Rechazo: " + motivo);
        a.setDevoluciones(ld);
        repo.save(cerrarSiCorresponde(a));
        return ResponseEntity.ok(d);
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ResponseEntity<?> anular(@PathVariable Long id) {
        AsignacionMaterial a = repo.findById(id).orElse(null);
        if (a == null) return error("Asignación no encontrada");
        if (nz(a.getCantidadUsada()) > 0 || nz(a.getCantidadDevuelta()) > 0 || nz(a.getCantidadPorValidar()) > 0)
            return error("No se puede anular: ya tiene usos o devoluciones (incluidas las pendientes de validar)");
        Product p = a.getProducto();
        if (p != null) {
            p.setUnidad((p.getUnidad() == null ? 0 : p.getUnidad()) + a.getCantidad());
            productos.save(p);
            stockSync.desdeProducto(p);
        }
        repo.deleteById(id);
        return ResponseEntity.ok().build();
    }

    private AsignacionMaterial cerrarSiCorresponde(AsignacionMaterial a) {
        if (a.getPendiente() <= 0) {
            a.setEstado("CERRADO");
            a.setFechaCierre(LocalDateTime.now());
        } else {
            a.setEstado("PARCIAL");
        }
        return a;
    }

    private void agregar(AsignacionMaterial a, String texto) {
        String previo = a.getBitacora() == null ? "" : a.getBitacora() + "\n";
        a.setBitacora(previo + linea(texto));
    }

    private int nz(Integer i) { return i == null ? 0 : i; }

    private void mov(Product p, int cantidad, String tipo, String responsable, String obs) {
        if (p == null) return;
        Movements m = new Movements();
        m.setProduct(p);
        m.setCantidad(cantidad);
        m.setTipo(tipo);
        m.setFecha(LocalDateTime.now());
        m.setResponsable(responsable);
        m.setObservaciones(obs);
        movimientos.save(m);
    }

    private String linea(String t) { return LocalDateTime.now().format(FMT) + " — " + t; }

    private Long numero(Object o) {
        if (o == null) return null;
        try { return Long.valueOf(String.valueOf(o).trim().split("\\.")[0]); } catch (Exception e) { return null; }
    }

    private String texto(Object o) { return o == null ? "" : String.valueOf(o).trim(); }

    private ResponseEntity<?> error(String msg) {
        return ResponseEntity.badRequest().body(Map.of("message", msg));
    }
}