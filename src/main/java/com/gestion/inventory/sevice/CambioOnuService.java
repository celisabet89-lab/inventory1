package com.gestion.inventory.sevice;

import com.gestion.inventory.domain.ClienteOnu;
import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.OnuMovimiento;
import com.gestion.inventory.domain.dtorecust.ServicioClienteRequests;
import com.gestion.inventory.repository.ClienteOnuRepository;
import com.gestion.inventory.repository.OnuMovimientoRepository;
import com.gestion.inventory.repository.OnuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

@Service
public class CambioOnuService {
    OnuRepository onus;
    OnuMovimientoRepository movimientos;
    ClienteOnuRepository clientes;
    HistorialClienteService historial;
    OnuStockService stock;

    public CambioOnuService(OnuRepository onus, OnuMovimientoRepository movimientos, ClienteOnuRepository clientes,
                            HistorialClienteService historial, OnuStockService stock) {
        this.onus = onus;
        this.movimientos = movimientos;
        this.clientes = clientes;
        this.historial = historial;
        this.stock = stock;
    }

    /** Deja la ONU instalada en el cliente (sale del almacén y baja el stock). */
    @Transactional
    public void instalarOnu(ServicioClienteRequests s, String quien) {
        if (s.getOnuId() == null) return;
        ClienteOnu c = clientes.findById(s.getClienteId())
                .orElseThrow(() -> new IllegalArgumentException("Selecciona un cliente válido"));
        Onu onu = onus.findById(s.getOnuId())
                .orElseThrow(() -> new IllegalArgumentException("No existe la ONU seleccionada"));
        boolean recojoPendiente = "Instalado".equalsIgnoreCase(texto(onu.getEstado())) && !texto(onu.getRecojoTecnico()).isBlank();
        if (!"Disponible".equalsIgnoreCase(texto(onu.getEstado())) && !"Asignada".equalsIgnoreCase(texto(onu.getEstado())) && !"Recogido".equalsIgnoreCase(texto(onu.getEstado())) && !recojoPendiente)
            throw new IllegalArgumentException("La ONU " + etiqueta(onu) + " no está disponible (estado: " + texto(onu.getEstado()) + ")");
        boolean salioDeAlmacen = OnuStockService.disponible(onu.getEstado());
        String anterior = onu.getEstado();
        poner(onu, c, s.getTecnico());
        if (salioDeAlmacen) stock.restar(onu);
        movimiento(onu, "INSTALACION", anterior, "Instalado", quien,
                "Instalada a " + c.getNombre() + (s.getTecnico() == null ? "" : " · técnico " + s.getTecnico()), s.getFecha());
        s.setOnuSerie(onu.getSerial());
        s.setOnuMarca(onu.getMarca());
        s.setOnuModelo(onu.getModelo());
    }

    @Transactional
    public ServicioClienteRequests cambiar(Map<String, Object> body, String quien) {
        Long clienteId = numero(body.get("clienteId"));
        ClienteOnu c = clienteId == null ? null : clientes.findById(clienteId).orElse(null);
        if (c == null) throw new IllegalArgumentException("Selecciona un cliente válido");
        Long nuevaId = numero(body.get("onuNuevaId"));
        if (nuevaId == null) throw new IllegalArgumentException("Selecciona la ONU que se instalará");
        Onu nueva = onus.findById(nuevaId).orElseThrow(() -> new IllegalArgumentException("No existe la ONU nueva"));
        if (!OnuStockService.disponible(nueva.getEstado()) && !"Asignada".equalsIgnoreCase(texto(nueva.getEstado())) && !"Recogido".equalsIgnoreCase(texto(nueva.getEstado())))
            throw new IllegalArgumentException("La ONU " + etiqueta(nueva) + " no está disponible (estado: " + texto(nueva.getEstado()) + ")");

        String tecnico = texto(body.get("tecnico")).trim();
        if (tecnico.isEmpty()) throw new IllegalArgumentException("Indica el técnico responsable del cambio");
        LocalDate fecha = body.get("fecha") == null || texto(body.get("fecha")).isBlank()
                ? LocalDate.now() : LocalDate.parse(texto(body.get("fecha")));
        if (fecha.isAfter(LocalDate.now())) throw new IllegalArgumentException("La fecha no puede ser futura");
        String motivo = texto(body.get("detalle")).trim();
        boolean defectuosa = Boolean.TRUE.equals(body.get("defectuosa"));
        Long anteriorId = numero(body.get("onuAnteriorId"));
        Onu anterior = anteriorId == null ? null : onus.findById(anteriorId).orElse(null);
        if (anterior == null && c.getNumeroContrato() != null) {
            anterior = onus.findAll().stream()
                    .filter(o -> "Instalado".equalsIgnoreCase(texto(o.getEstado()))
                            && c.getNumeroContrato().equals(o.getContrato()) && !o.getId().equals(nueva.getId()))
                    .findFirst().orElse(null);
        }

        boolean salioDeAlmacen = OnuStockService.disponible(nueva.getEstado());
        String estadoNueva = nueva.getEstado();
        poner(nueva, c, tecnico);
        if (salioDeAlmacen) stock.restar(nueva);
        movimiento(nueva, "CAMBIO_ONU", estadoNueva, "Instalado", quien,
                "Cambio de ONU en " + c.getNombre() + " (entra)" + (motivo.isEmpty() ? "" : " · " + motivo), fecha);

        if (anterior != null) {
            String estadoAnt = anterior.getEstado();
            String nuevoEstado = defectuosa ? "Defectuoso" : "Observado";
            anterior.setEstado(nuevoEstado);
            anterior.setContrato(null);
            anterior.setTipoPortador("Técnico");
            anterior.setPortador(tecnico);
            anterior.setAlmacen(null);
            onus.save(anterior);
            movimiento(anterior, "CAMBIO_ONU", estadoAnt, nuevoEstado, quien,
                    "Retirada de " + c.getNombre() + " por cambio de ONU" + (motivo.isEmpty() ? "" : " · " + motivo), fecha);
        }

        ServicioClienteRequests s = new ServicioClienteRequests();
        s.setClienteId(c.getId());
        s.setTipo("CAMBIO_ONU");
        s.setFecha(fecha);
        s.setTecnico(tecnico);
        s.setBarrio(texto(body.get("barrio")).trim());
        s.setDetalle(motivo);
        s.setOnuId(nueva.getId());
        s.setOnuSerie(nueva.getSerial());
        s.setOnuMarca(nueva.getMarca());
        s.setOnuModelo(nueva.getModelo());
        if (anterior != null) {
            s.setOnuAnteriorId(anterior.getId());
            s.setOnuAnteriorSerie(anterior.getSerial());
        }
        s.setRegistradoPor(quien);
        return historial.agregar(s);
    }

    private void poner(Onu onu, ClienteOnu c, String tecnico) {
        onu.setEstado("Instalado");
        onu.setRecojoTecnico(null);
        onu.setRecojoFecha(null);
        onu.setRecojoObservaciones(null);
        onu.setInstaladaPor(tecnico == null || tecnico.isBlank() ? null : tecnico.trim());
        onu.setTipoPortador("Cliente");
        onu.setPortador(c.getNombre());
        onu.setAlmacen(null);
        if (c.getNumeroContrato() != null) onu.setContrato(c.getNumeroContrato());
        onus.save(onu);
    }

    private void movimiento(Onu onu, String tipo, String anterior, String nuevo, String usuario, String detalle, LocalDate fecha) {
        OnuMovimiento m = new OnuMovimiento();
        m.setOnu(onu);
        m.setFecha(fecha == null ? LocalDateTime.now() : fecha.atTime(java.time.LocalTime.now()));
        m.setTipo(tipo);
        m.setEstadoAnterior(anterior);
        m.setEstadoNuevo(nuevo);
        m.setUsuario(usuario);
        m.setDetalle(detalle);
        movimientos.save(m);
    }

    private static String etiqueta(Onu o) { return o.getSerial() != null ? o.getSerial() : "#" + o.getId(); }
    private static String texto(Object o) { return o == null ? "" : String.valueOf(o); }
    private static Long numero(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.valueOf(String.valueOf(o).replaceAll("\\.0+$", "")); } catch (NumberFormatException e) { return null; }
    }
}
