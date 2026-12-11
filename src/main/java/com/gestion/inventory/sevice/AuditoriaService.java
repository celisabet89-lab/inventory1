package com.gestion.inventory.sevice;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.gestion.inventory.domain.AuditoriaRegistro;
import com.gestion.inventory.repository.AuditoriaRepository;

@Service
public class AuditoriaService {

    private static final Logger log = LoggerFactory.getLogger(AuditoriaService.class);
    private static final String HASH_INICIAL = "0".repeat(64);
    private static final int LOTE = 500;

    private final AuditoriaRepository repo;

    public AuditoriaService(AuditoriaRepository repo) {
        this.repo = repo;
    }
    public synchronized void registrar(String usuario, String cargo, String metodo, String ruta,
                                       Integer estado, String ip, String detalle) {
        try {
            AuditoriaRegistro r = new AuditoriaRegistro();
            r.setFecha(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
            r.setUsuario(usuario);
            r.setCargo(cargo);
            r.setMetodo(metodo);
            r.setRuta(recortar(ruta, 500));
            r.setEstadoHttp(estado);
            r.setIp(recortar(ip, 64));
            r.setDetalle(detalle);
            r.setHashAnterior(repo.findTopByOrderByIdDesc().map(AuditoriaRegistro::getHash).orElse(HASH_INICIAL));
            r.setHash(calcularHash(r));
            repo.save(r);
        } catch (Exception e) {
            log.error("No se pudo guardar el registro de auditoría ({} {}): {}", metodo, ruta, e.getMessage());
        }}
    public Page<AuditoriaRegistro> listar(String usuario, LocalDateTime desde, LocalDateTime hasta, Pageable pageable) {
        boolean sinFiltro = (usuario == null || usuario.isBlank()) && desde == null && hasta == null;
        if (sinFiltro) return repo.findAllByOrderByIdDesc(pageable);
        return repo.buscar(
                usuario == null ? "" : usuario.trim(),
                desde == null ? LocalDateTime.of(1970, 1, 1, 0, 0) : desde,
                hasta == null ? LocalDateTime.of(9999, 12, 31, 23, 59, 59) : hasta,
                pageable);
    }
    public Map<String, Object> verificar() {
        long total = 0;
        Long alterado = null;
        String esperadoAnterior = HASH_INICIAL;
        int pagina = 0;
        Page<AuditoriaRegistro> lote;
        do {
            lote = repo.findAll(PageRequest.of(pagina++, LOTE, Sort.by("id").ascending()));
            for (AuditoriaRegistro r : lote.getContent()) {
                total++;
                if (alterado == null) {
                    boolean encadenadoOk = esperadoAnterior.equals(r.getHashAnterior());
                    boolean hashOk = calcularHash(r).equals(r.getHash());
                    if (!encadenadoOk || !hashOk) alterado = r.getId();
                }
                esperadoAnterior = r.getHash();
            }
        } while (lote.hasNext());

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ok", alterado == null);
        res.put("total", total);
        res.put("primerRegistroAlterado", alterado);
        return res;
    }

    private static String calcularHash(AuditoriaRegistro r) {
        String base = String.join("|",
                n(r.getHashAnterior()), n(r.getFecha()), n(r.getUsuario()), n(r.getCargo()),
                n(r.getMetodo()), n(r.getRuta()), n(r.getEstadoHttp()), n(r.getIp()), n(r.getDetalle()));
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(base.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(64);
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 no disponible", e);
        }
    }

    private static String n(Object o) {
        return o == null ? "" : o.toString();
    }

    private static String recortar(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }
}
