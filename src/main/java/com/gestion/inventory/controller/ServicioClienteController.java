package com.gestion.inventory.controller;

import com.gestion.inventory.domain.dtorecust.ServicioClienteRequests;
import com.gestion.inventory.repository.ClienteOnuRepository;
import com.gestion.inventory.sevice.CambioOnuService;
import com.gestion.inventory.sevice.HistorialClienteService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/servicio-cliente")
@CrossOrigin(origins = "*")
public class ServicioClienteController {

    @Autowired
    HistorialClienteService repo;
    @Autowired
    ClienteOnuRepository clientes;
    @Autowired
    CambioOnuService cambioOnu;

    @GetMapping
    public List<ServicioClienteRequests> listar(@RequestParam(required = false) Long clienteId) {
        return clienteId == null ? repo.todos()
                : repo.deCliente(clienteId);
    }

    @PostMapping
    public ResponseEntity<?> crear(@RequestBody ServicioClienteRequests body, HttpServletRequest req) {
        String err = validar(body);
        if (err != null) return error(err);
        if ("INSTALACION".equals(body.getTipo()) && repo.existeTipo(body.getClienteId(), "INSTALACION"))
            return error("Este cliente ya tiene registrada su instalación. Edita ese registro o agrega un mantenimiento.");
        body.setId(null);
        try {
            if ("INSTALACION".equals(body.getTipo())) cambioOnu.instalarOnu(body, quien(body.getRegistradoPor(), req));
            else { body.setOnuId(null); body.setOnuSerie(null); body.setOnuMarca(null); body.setOnuModelo(null); }
        } catch (IllegalArgumentException e) { return error(e.getMessage()); }
        return ResponseEntity.ok(repo.agregar(body));
    }

    @PostMapping("/cambio-onu")
    public ResponseEntity<?> cambioOnu(@RequestBody Map<String, Object> body, HttpServletRequest req) {
        try {
            return ResponseEntity.ok(cambioOnu.cambiar(body, quien(body.get("registradoPor") == null ? null : String.valueOf(body.get("registradoPor")), req)));
        } catch (IllegalArgumentException | java.time.format.DateTimeParseException e) {
            return error(e.getMessage());
        }
    }

    private static String quien(String dado, HttpServletRequest req) {
        if (dado != null && !dado.isBlank()) return dado;
        Object u = req.getAttribute("usuario");
        return u == null ? "sistema" : String.valueOf(u);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> editar(@PathVariable Long id, @RequestBody ServicioClienteRequests body) {
        ServicioClienteRequests s = repo.buscar(id).orElse(null);
        if (s == null) return error("Registro no encontrado");
        body.setClienteId(s.getClienteId());
        if (body.getTipo() == null || body.getTipo().isBlank()) body.setTipo(s.getTipo());
        String err = validar(body);
        if (err != null) return error(err);
        if (!body.getTipo().equals(s.getTipo())) {
            if ("INSTALACION".equals(body.getTipo()) && repo.existeTipo(s.getClienteId(), "INSTALACION"))
                return error("Este cliente ya tiene registrada su instalación.");
            if ("CAMBIO_ONU".equals(body.getTipo()) && s.getOnuId() == null)
                return error("Para registrar un cambio de ONU usa la opción «Cambio de ONU».");
        }
        s.setTipo(body.getTipo());
        s.setFecha(body.getFecha());
        s.setTecnico(body.getTecnico());
        s.setDetalle(body.getDetalle());
        s.setBarrio(body.getBarrio() == null ? null : body.getBarrio().trim());
        return ResponseEntity.ok(repo.actualizar(s));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        if (!repo.eliminar(id)) return error("Registro no encontrado");
        return ResponseEntity.ok(Map.of("mensaje", "Registro eliminado"));
    }

    private String validar(ServicioClienteRequests s) {
        if (s.getClienteId() == null || !clientes.existsById(s.getClienteId())) return "Selecciona un cliente válido";
        String tipo = s.getTipo() == null || s.getTipo().isBlank() ? "MANTENIMIENTO" : s.getTipo().trim().toUpperCase();
        if (!tipo.equals("INSTALACION") && !tipo.equals("MANTENIMIENTO") && !tipo.equals("CAMBIO_ONU"))
            return "El tipo debe ser INSTALACION, MANTENIMIENTO o CAMBIO_ONU";
        s.setTipo(tipo);
        if (s.getFecha() == null) return "Indica la fecha";
        if (s.getFecha().isAfter(LocalDate.now())) return "La fecha no puede ser futura";
        if (s.getTecnico() == null || s.getTecnico().isBlank()) return "Indica el técnico que realizó el trabajo";
        s.setTecnico(s.getTecnico().trim());
        if ((tipo.equals("MANTENIMIENTO")) && (s.getDetalle() == null || s.getDetalle().isBlank()))
            return "Describe el mantenimiento realizado";
        return null;
    }

    private ResponseEntity<Map<String, String>> error(String m) {
        return ResponseEntity.badRequest().body(Map.of("mensaje", m, "error", m));
    }
}
