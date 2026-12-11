package com.gestion.inventory.sevice;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.gestion.inventory.domain.ClienteOnu;
import com.gestion.inventory.domain.dtorecust.ServicioClienteRequests;
import com.gestion.inventory.repository.ClienteOnuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Service
public class HistorialClienteService {

    private static final long FACTOR = 1_000_000L;

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Contenedor {
        public long siguiente = 1;
        public List<ServicioClienteRequests> items = new ArrayList<>();
    }

    private final ClienteOnuRepository clientes;

    public HistorialClienteService(ClienteOnuRepository clientes) {
        this.clientes = clientes;
    }

    private Contenedor leer(ClienteOnu c) {
        String json = c.getHistorialJson();
        if (json == null || json.isBlank()) return new Contenedor();
        try {
            Contenedor k = MAPPER.readValue(json, Contenedor.class);
            if (k.items == null) k.items = new ArrayList<>();
            return k;
        } catch (Exception e) {
            throw new IllegalStateException("El historial del cliente " + c.getId() + " está dañado", e);
        }
    }

    private void escribir(ClienteOnu c, Contenedor k) {
        try {
            c.setHistorialJson(MAPPER.writeValueAsString(k));
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo guardar el historial del cliente", e);
        }
        clientes.save(c);
    }

    private static final Comparator<ServicioClienteRequests> ORDEN = Comparator
            .comparing((ServicioClienteRequests s) -> s.getFecha() == null ? LocalDate.MIN : s.getFecha()).reversed()
            .thenComparing(Comparator.comparing((ServicioClienteRequests s) -> s.getId() == null ? 0L : s.getId()).reversed());

    @Transactional(readOnly = true)
    public List<ServicioClienteRequests> deCliente(Long clienteId) {
        return clientes.findById(clienteId).map(c -> {
            List<ServicioClienteRequests> l = new ArrayList<>(leer(c).items);
            l.sort(ORDEN);
            return l;
        }).orElseGet(ArrayList::new);
    }

    @Transactional(readOnly = true)
    public List<ServicioClienteRequests> todos() {
        List<ServicioClienteRequests> l = new ArrayList<>();
        for (ClienteOnu c : clientes.findAll()) l.addAll(leer(c).items);
        l.sort(ORDEN);
        return l;
    }

    @Transactional(readOnly = true)
    public boolean existeTipo(Long clienteId, String tipo) {
        return clientes.findById(clienteId)
                .map(c -> leer(c).items.stream().anyMatch(s -> tipo.equals(s.getTipo())))
                .orElse(false);
    }

    @Transactional(readOnly = true)
    public Optional<ServicioClienteRequests> buscar(Long id) {
        if (id == null) return Optional.empty();
        return clientes.findById(id / FACTOR)
                .flatMap(c -> leer(c).items.stream().filter(s -> id.equals(s.getId())).findFirst());
    }

    @Transactional
    public ServicioClienteRequests agregar(ServicioClienteRequests s) {
        ClienteOnu c = clientes.findById(s.getClienteId())
                .orElseThrow(() -> new IllegalArgumentException("Selecciona un cliente válido"));
        Contenedor k = leer(c);
        long max = k.items.stream().mapToLong(i -> i.getId() == null ? 0 : i.getId() % FACTOR).max().orElse(0);
        long seq = Math.max(k.siguiente, max + 1);
        s.setId(c.getId() * FACTOR + seq);
        k.siguiente = seq + 1;
        if (s.getFecha() == null) s.setFecha(LocalDate.now());
        s.setRegistradoEn(LocalDateTime.now());
        k.items.add(s);
        escribir(c, k);
        return s;
    }

    @Transactional
    public ServicioClienteRequests actualizar(ServicioClienteRequests s) {
        ClienteOnu c = clientes.findById(s.getClienteId())
                .orElseThrow(() -> new IllegalArgumentException("Registro no encontrado"));
        Contenedor k = leer(c);
        for (int i = 0; i < k.items.size(); i++) {
            if (s.getId().equals(k.items.get(i).getId())) {
                k.items.set(i, s);
                escribir(c, k);
                return s;
            }
        }
        throw new IllegalArgumentException("Registro no encontrado");
    }

    @Transactional
    public boolean eliminar(Long id) {
        if (id == null) return false;
        ClienteOnu c = clientes.findById(id / FACTOR).orElse(null);
        if (c == null) return false;
        Contenedor k = leer(c);
        boolean quitado = k.items.removeIf(s -> id.equals(s.getId()));
        if (quitado) escribir(c, k);
        return quitado;
    }
}
