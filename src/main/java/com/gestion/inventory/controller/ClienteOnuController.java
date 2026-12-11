package com.gestion.inventory.controller;

import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.gestion.inventory.domain.ClienteOnu;
import com.gestion.inventory.domain.TipoClienteOnu;
import com.gestion.inventory.repository.ClienteOnuRepository;
import com.gestion.inventory.repository.TipoClienteOnuRepository;

@RestController
@RequestMapping("/api/cliente-onu")
@CrossOrigin(origins = "*")
public class ClienteOnuController {
    @Autowired ClienteOnuRepository repo;
    @Autowired TipoClienteOnuRepository tipos;
    @GetMapping
    public List<ClienteOnu> getAll() { return repo.findAll(); }
    @GetMapping("/buscar")
    public List<ClienteOnu> buscar(@RequestParam(defaultValue = "") String q) {
        String t = norm(q);
        if (t.isEmpty()) return List.of();
        return repo.findAll().stream()
                .filter(c -> norm(c.getNombre()).contains(t) || norm(c.getCi()).contains(t)
                        || (c.getNumeroContrato() != null && String.valueOf(c.getNumeroContrato()).contains(t)))
                .limit(15).collect(java.util.stream.Collectors.toList());
    }
    @GetMapping("/existe")
    public Map<String, Object> existe(@RequestParam(required = false) String ci,
                                      @RequestParam(required = false) Long contrato,
                                      @RequestParam(required = false) Long excluirId) {
        Map<String, Object> r = new java.util.LinkedHashMap<>();
        String c = ci == null ? "" : ci.trim();
        if (!c.isEmpty())
            for (ClienteOnu o : repo.findByCiIgnoreCase(c))
                if (excluirId == null || !o.getId().equals(excluirId)) { r.put("ci", o.getNombre()); break; }
        if (contrato != null)
            for (ClienteOnu o : repo.findAll())
                if (contrato.equals(o.getNumeroContrato()) && (excluirId == null || !o.getId().equals(excluirId))) { r.put("contrato", o.getNombre()); break; }
        r.put("duplicado", r.containsKey("ci") || r.containsKey("contrato"));
        return r;
    }
    private static String norm(String s) {
        if (s == null) return "";
        return java.text.Normalizer.normalize(s.trim().toLowerCase(), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {return repo.findById(id).<ResponseEntity<?>>map(ResponseEntity::ok)
            .orElseGet(() -> error("Cliente no encontrado"));
    }
    @PostMapping
    public ResponseEntity<?> save(@RequestBody ClienteOnu body) {
        String err = validar(body, null);
        if (err != null) return error(err);
        body.setId(null);
        body.setTipoCliente(resolverTipo(body.getTipoCliente()));
        return ResponseEntity.ok(repo.save(body));
    }
    @PutMapping("/{id}")
    public ResponseEntity<?> update(@PathVariable Long id, @RequestBody ClienteOnu body) {
        ClienteOnu c = repo.findById(id).orElse(null);
        if (c == null) return error("Cliente no encontrado");
        String err = validar(body, id);
        if (err != null) return error(err);
        c.setNombre(body.getNombre().trim());
        c.setCi(body.getCi());
        c.setCelular(body.getCelular());
        c.setDireccion(body.getDireccion());
        c.setUbicacion(body.getUbicacion());
        c.setFechaNacimiento(body.getFechaNacimiento());
        c.setNumeroContrato(body.getNumeroContrato());
        c.setTipoCliente(resolverTipo(body.getTipoCliente()));
        return ResponseEntity.ok(repo.save(c));
    }
    @PatchMapping("/{id}/estado")
    public ResponseEntity<?> cambiarEstado(@PathVariable Long id, @RequestBody Map<String, String> body) {
        String estado = body.get("estado") == null ? "" : body.get("estado").trim().toUpperCase();
        if (!estado.equals("ACTIVO") && !estado.equals("INACTIVO")) return error("Estado inválido");
        ClienteOnu c = repo.findById(id).orElse(null);
        if (c == null) return error("Cliente no encontrado");
        c.setEstado(estado);
        return ResponseEntity.ok(repo.save(c));
    }
    @DeleteMapping("/{id}")
    public ResponseEntity<?> delete(@PathVariable Long id) {repo.deleteById(id);return ResponseEntity.ok().build();}
    private String validar(ClienteOnu b, Long idActual) {
        if (b.getNombre() == null || b.getNombre().isBlank()) return "El nombre es obligatorio";
        if (b.getNumeroContrato() != null) {
            boolean repetido = idActual == null
                    ? repo.existsByNumeroContrato(b.getNumeroContrato())
                    : repo.existsByNumeroContratoAndIdNot(b.getNumeroContrato(), idActual);
            if (repetido) return "El contrato N° " + b.getNumeroContrato() + " ya está registrado";
        }
        String ci = b.getCi() == null ? "" : b.getCi().trim();
        if (!ci.isEmpty()) {
            for (ClienteOnu o : repo.findByCiIgnoreCase(ci))
                if (idActual == null || !o.getId().equals(idActual))
                    return "Este cliente ya existe: el CI " + ci + " pertenece a " + o.getNombre();
        }
        String cel = b.getCelular() == null ? "" : b.getCelular().trim();
        if (!cel.isEmpty()) {
            for (ClienteOnu o : repo.findByNombreIgnoreCaseAndCelular(b.getNombre().trim(), cel))
                if (idActual == null || !o.getId().equals(idActual))
                    return "Este cliente ya existe: " + o.getNombre() + " con el mismo celular";
        }
        return null;
    }
    private TipoClienteOnu resolverTipo(TipoClienteOnu t) {
        if (t == null || t.getId() == null) return null;
        return tipos.findById(t.getId()).orElse(null);
    }
    private ResponseEntity<?> error(String msg) {
        return ResponseEntity.badRequest().body(Map.of("message", msg));
    }
}