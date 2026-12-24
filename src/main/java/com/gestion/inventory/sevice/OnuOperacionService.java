package com.gestion.inventory.sevice;

import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.OnuMovimiento;
import com.gestion.inventory.domain.dtorecust.OnuOperacionRequest;
import com.gestion.inventory.domain.ClienteOnu;
import com.gestion.inventory.repository.ClienteOnuRepository;
import com.gestion.inventory.repository.OnuMovimientoRepository;
import com.gestion.inventory.repository.OnuRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Service
public class OnuOperacionService {
    private static final Set<String> ESTADOS_DIAGNOSTICO = Set.of("Disponible", "Defectuoso", "Observado", "Mantenimiento");
    OnuRepository onuRepository;
    private static final Set<String> CARGOS = Set.of("Técnico", "Administrador", "Encargado");
    OnuMovimientoRepository movimientoRepository;
    ClienteOnuRepository clienteOnuRepository;
    OnuStockService stockService;

    public OnuOperacionService(OnuRepository onuRepository, OnuMovimientoRepository movimientoRepository,
                               ClienteOnuRepository clienteOnuRepository, OnuStockService stockService) {
        this.onuRepository = onuRepository;
        this.movimientoRepository = movimientoRepository;
        this.clienteOnuRepository = clienteOnuRepository;
        this.stockService = stockService;
    }

    @Transactional
    public List<OnuMovimiento> asignar(OnuOperacionRequest req) {
        String tipoDestino = req.getTipoDestino() == null || req.getTipoDestino().isBlank()
                ? "USUARIO" : req.getTipoDestino().trim().toUpperCase();
        String tipoPortador;
        String nombre;
        Long contratoCliente = null;
        switch (tipoDestino) {
            case "USUARIO" -> {
                nombre = exigirTexto(req.getUsuario(), "Selecciona el usuario al que se asigna");
                tipoPortador = exigirTexto(req.getCargo(), "Indica si es Técnico, Administrador o Encargado");
                if (!CARGOS.contains(tipoPortador)) {
                    throw new IllegalArgumentException("Cargo no válido: " + tipoPortador);
                }
            }
            case "EMPRESA" -> {
                nombre = exigirTexto(req.getEmpresa(), "Escribe el nombre de la empresa");
                tipoPortador = "Empresa";
            }
            case "CLIENTE" -> {
                if (req.getClienteId() == null) throw new IllegalArgumentException("Selecciona el cliente");
                ClienteOnu c = clienteOnuRepository.findById(req.getClienteId())
                        .orElseThrow(() -> new IllegalArgumentException("No existe el cliente seleccionado"));
                nombre = c.getNombre();
                tipoPortador = "Cliente";
                contratoCliente = c.getNumeroContrato() != null ? c.getNumeroContrato() : req.getContrato();
            }
            default -> throw new IllegalArgumentException("Tipo de destino no válido: " + tipoDestino);
        }
        String usuario = nombre;
        String estadoFinal = "CLIENTE".equals(tipoDestino) ? "Instalado" : "Asignada";
        String destinoTexto = tipoPortador + ": " + nombre;
        List<OnuOperacionRequest.Item> items = exigirItems(req);

        List<Onu> onus = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        for (OnuOperacionRequest.Item item : items) {
            Onu onu = buscar(item.getOnuId());
            if (!"Disponible".equalsIgnoreCase(texto(onu.getEstado()))) {
                errores.add(etiqueta(onu) + " no está disponible (estado: " + texto(onu.getEstado()) + ")");
            }
            onus.add(onu);
        }
        fallarSiHayErrores(errores);

        List<OnuMovimiento> resultado = new ArrayList<>();
        for (int i = 0; i < onus.size(); i++) {
            Onu onu = onus.get(i);
            String anterior = onu.getEstado();
            String almacenOrigen = onu.getAlmacen();

            onu.setEstado(estadoFinal);
            onu.setTipoPortador(tipoPortador);
            onu.setPortador(usuario);
            onu.setAlmacen(null);
            if (contratoCliente != null) onu.setContrato(contratoCliente);
            onuRepository.save(onu);
            stockService.restar(onu);

            resultado.add(movimientoRepository.save(
                    movimiento(req, onu, "ASIGNACION", anterior, estadoFinal, destinoTexto, almacenOrigen,
                            unir(req.getObservaciones(), items.get(i).getObservaciones()))));
        }
        return resultado;
    }

    @Transactional
    public List<OnuMovimiento> transferir(OnuOperacionRequest req) {
        String destino = exigirTexto(req.getUsuario(), "Selecciona el técnico que recibe las ONUs");
        List<OnuOperacionRequest.Item> items = exigirItems(req);

        List<Onu> onus = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        for (OnuOperacionRequest.Item item : items) {
            Onu onu = buscar(item.getOnuId());
            if (!"Técnico".equalsIgnoreCase(texto(onu.getTipoPortador()))) {
                errores.add(etiqueta(onu) + " no está en manos de un técnico");
            } else if (destino.equalsIgnoreCase(texto(onu.getPortador()))) {
                errores.add(etiqueta(onu) + " ya está a cargo de " + destino);
            }
            onus.add(onu);
        }
        fallarSiHayErrores(errores);

        List<OnuMovimiento> resultado = new ArrayList<>();
        for (int i = 0; i < onus.size(); i++) {
            Onu onu = onus.get(i);
            String origen = texto(onu.getPortador());
            onu.setPortador(destino);
            onuRepository.save(onu);

            OnuMovimiento m = movimiento(req, onu, "TRANSFERENCIA", onu.getEstado(), onu.getEstado(), destino, null,
                    unir("De " + origen + " a " + destino, unir(req.getObservaciones(), items.get(i).getObservaciones())));
            m.setCargo("Técnico");
            resultado.add(movimientoRepository.save(m));
        }
        return resultado;
    }

    @Transactional
    public List<OnuMovimiento> recojo(OnuOperacionRequest req) {
        String tecnico = exigirTexto(req.getUsuario(), "Selecciona el técnico que recoge");
        List<OnuOperacionRequest.Item> items = exigirItems(req);

        List<Onu> onus = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        for (OnuOperacionRequest.Item item : items) {
            Onu onu = buscar(item.getOnuId());
            if (!"Cliente".equalsIgnoreCase(texto(onu.getTipoPortador()))
                    || !("Instalado".equalsIgnoreCase(texto(onu.getEstado()))
                    || "Asignada".equalsIgnoreCase(texto(onu.getEstado())))) {
                errores.add(etiqueta(onu) + " no está asignada a un cliente; solo se recogen ONUs de clientes");
            }
            onus.add(onu);
        }
        fallarSiHayErrores(errores);

        List<OnuMovimiento> resultado = new ArrayList<>();
        for (int i = 0; i < onus.size(); i++) {
            Onu onu = onus.get(i);
            onu.setRecojoTecnico(tecnico);
            onu.setRecojoFecha(req.getFecha() == null ? java.time.LocalDate.now() : req.getFecha());
            onu.setRecojoObservaciones(unir(req.getObservaciones(), items.get(i).getObservaciones()));
            onuRepository.save(onu);
            resultado.add(movimientoRepository.save(
                    movimiento(req, onu, "RECOJO_AUTORIZADO", onu.getEstado(), onu.getEstado(), tecnico, null,
                            unir("Recojo autorizado a " + tecnico + " (cliente " + texto(onu.getPortador()) + ")",
                                    unir(req.getObservaciones(), items.get(i).getObservaciones())))));
        }
        return resultado;
    }

    @Transactional
    public List<OnuMovimiento> confirmarRecojo(OnuOperacionRequest req) {
        String tecnico = exigirTexto(req.getUsuario(), "Indica el técnico que recogió");
        List<OnuOperacionRequest.Item> items = exigirItems(req);

        List<Onu> onus = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        for (OnuOperacionRequest.Item item : items) {
            Onu onu = buscar(item.getOnuId());
            if (texto(onu.getRecojoTecnico()).isBlank()) {
                errores.add(etiqueta(onu) + " no tiene un recojo autorizado");
            } else if (!texto(onu.getRecojoTecnico()).equalsIgnoreCase(tecnico)) {
                errores.add(etiqueta(onu) + " está autorizada para " + onu.getRecojoTecnico());
            } else if (!"Cliente".equalsIgnoreCase(texto(onu.getTipoPortador()))) {
                errores.add(etiqueta(onu) + " ya no está con el cliente (se instaló en otro o ya fue recogida)");
            }
            onus.add(onu);
        }
        fallarSiHayErrores(errores);

        List<OnuMovimiento> resultado = new ArrayList<>();
        for (int i = 0; i < onus.size(); i++) {
            Onu onu = onus.get(i);
            String anterior = onu.getEstado();
            Long contrato = onu.getContrato();
            String cliente = texto(onu.getPortador());
            onu.setEstado("Recogido");
            onu.setTipoPortador("Técnico");
            onu.setPortador(tecnico);
            onu.setContrato(null);
            onu.setRecojoTecnico(null);
            onu.setRecojoFecha(null);
            onu.setRecojoObservaciones(null);
            onuRepository.save(onu);
            resultado.add(movimientoRepository.save(
                    movimiento(req, onu, "RECOJO", anterior, "Recogido", tecnico, null,
                            unir("Recogida en el cliente " + cliente + (contrato == null ? "" : " (contrato N° " + contrato + ")"),
                                    unir(req.getObservaciones(), items.get(i).getObservaciones())))));
        }
        return resultado;
    }
    @Transactional
    public List<OnuMovimiento> retirar(OnuOperacionRequest req) {
        String destino = req.getTipoDestino() == null ? "" : req.getTipoDestino().trim().toUpperCase();
        if (!Set.of("ALMACEN", "TECNICO", "CLIENTE").contains(destino))
            throw new IllegalArgumentException("Elige el destino del retiro: almacén, técnico u otro cliente");
        String tecnico = null;
        String almacen = null;
        ClienteOnu nuevoCliente = null;
        switch (destino) {
            case "TECNICO" -> tecnico = exigirTexto(req.getUsuario(), "Selecciona el técnico que recibe la ONU");
            case "ALMACEN" -> almacen = req.getAlmacen() == null || req.getAlmacen().isBlank()
                    ? "Almacén de Mantenimiento" : req.getAlmacen().trim();
            default -> {
                if (req.getClienteId() == null) throw new IllegalArgumentException("Selecciona el cliente al que se reasigna");
                nuevoCliente = clienteOnuRepository.findById(req.getClienteId())
                        .orElseThrow(() -> new IllegalArgumentException("No existe el cliente seleccionado"));
            }
        }
        List<OnuOperacionRequest.Item> items = exigirItems(req);
        List<Onu> onus = new ArrayList<>();
        List<String> errores = new ArrayList<>();
        for (OnuOperacionRequest.Item item : items) {
            Onu onu = buscar(item.getOnuId());
            boolean deTecnico = "Técnico".equalsIgnoreCase(texto(onu.getTipoPortador()))
                    && ("Asignada".equalsIgnoreCase(texto(onu.getEstado())) || "Recogido".equalsIgnoreCase(texto(onu.getEstado())));
            if (deTecnico && "ALMACEN".equals(destino)) {
            } else if (!"Cliente".equalsIgnoreCase(texto(onu.getTipoPortador()))
                    || !("Instalado".equalsIgnoreCase(texto(onu.getEstado())) || "Asignada".equalsIgnoreCase(texto(onu.getEstado())))) {
                errores.add(etiqueta(onu) + " no está instalada en un cliente");
            } else if (nuevoCliente != null && texto(onu.getPortador()).equalsIgnoreCase(texto(nuevoCliente.getNombre()))) {
                errores.add(etiqueta(onu) + " ya está con ese cliente");
            }
            onus.add(onu);
        }
        fallarSiHayErrores(errores);

        List<OnuMovimiento> resultado = new ArrayList<>();
        for (int i = 0; i < onus.size(); i++) {
            Onu onu = onus.get(i);
            String anterior = onu.getEstado();
            boolean veniaDeTecnico = "Técnico".equalsIgnoreCase(texto(onu.getTipoPortador()));
            String clienteAnterior = texto(onu.getPortador());
            Long contratoAnterior = onu.getContrato();
            String tipo;
            String nuevoEstado;
            String quien;
            if (nuevoCliente != null) {
                tipo = "REASIGNACION";
                nuevoEstado = "Instalado";
                onu.setPortador(nuevoCliente.getNombre());
                onu.setTipoPortador("Cliente");
                onu.setContrato(nuevoCliente.getNumeroContrato());
                quien = nuevoCliente.getNombre();
            } else {
                tipo = "RETIRO";
                nuevoEstado = "Recogido";
                onu.setContrato(null);
                if (tecnico != null) {
                    onu.setTipoPortador("Técnico");
                    onu.setPortador(tecnico);
                    onu.setAlmacen(null);
                    quien = tecnico;
                } else {
                    onu.setTipoPortador("Almacén");
                    onu.setPortador(almacen);
                    onu.setAlmacen(almacen);
                    quien = almacen;
                }
            }
            onu.setEstado(nuevoEstado);
            onu.setRecojoTecnico(null);
            onu.setRecojoFecha(null);
            onu.setRecojoObservaciones(null);
            onuRepository.save(onu);
            String detalle = veniaDeTecnico ? "Devuelta al " + almacen + " por el técnico " + clienteAnterior + " para revisión"
                    : "Retirada del cliente " + clienteAnterior
                    + (contratoAnterior == null ? "" : " (contrato N° " + contratoAnterior + ")")
                    + (nuevoCliente != null ? " y reasignada a " + nuevoCliente.getNombre()
                    : tecnico != null ? "; queda a cargo del técnico " + tecnico : "; vuelve al " + almacen + " para revisión");
            OnuMovimiento m = movimiento(req, onu, tipo, anterior, nuevoEstado, quien, almacen,
                    unir(detalle, unir(req.getObservaciones(), items.get(i).getObservaciones())));
            resultado.add(movimientoRepository.save(m));
        }
        return resultado;
    }

    @Transactional
    public OnuMovimiento diagnosticar(OnuOperacionRequest req) {
        Onu onu = buscar(req.getOnuId());
        String estadoNuevo = exigirTexto(req.getEstadoNuevo(), "Selecciona el estado de la ONU");
        String diagnostico = exigirTexto(req.getDiagnostico(), "Escribe el diagnóstico");

        if (!ESTADOS_DIAGNOSTICO.contains(estadoNuevo)) {
            throw new IllegalArgumentException("Estado no válido para un diagnóstico: " + estadoNuevo);
        }
        String actual = texto(onu.getEstado());
        if (!(actual.equalsIgnoreCase("Mantenimiento") || actual.equalsIgnoreCase("En Reparación")
                || actual.equalsIgnoreCase("Recogido"))) {
            throw new IllegalArgumentException(etiqueta(onu) + " no está en mantenimiento (estado: " + actual + ")");
        }
        String anterior = onu.getEstado();
        onu.setEstado(estadoNuevo);
        onu.setObservaciones(diagnostico.length() > 250 ? diagnostico.substring(0, 250) : diagnostico);
        onu.aplicarAlmacenAutomatico();
        String almacen = onu.getAlmacen() == null ? "" : onu.getAlmacen();
        if (!almacen.isEmpty()) {
            onu.setTipoPortador("Almacén");
            onu.setPortador(almacen);
        }
        onuRepository.save(onu);
        if (estadoNuevo.equals("Disponible") && !OnuStockService.disponible(anterior)) {
            stockService.vincular(onu, stockService.sumar(onu));
            onuRepository.save(onu);
        }

        return movimientoRepository.save(
                movimiento(req, onu, "DIAGNOSTICO", anterior, estadoNuevo, null, almacen.isEmpty() ? null : almacen, diagnostico));
    }

    public List<OnuMovimiento> movimientos() {
        return movimientoRepository.findAllByOrderByFechaDesc();
    }

    public List<OnuMovimiento> movimientosDe(Long onuId) {
        return movimientoRepository.findByOnu_IdOrderByFechaDesc(onuId);
    }


    private Onu buscar(Long id) {
        if (id == null) throw new IllegalArgumentException("Falta el código de la ONU");
        return onuRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("No existe la ONU con código " + id));
    }

    private List<OnuOperacionRequest.Item> exigirItems(OnuOperacionRequest req) {
        if (req.getItems() == null || req.getItems().isEmpty()) {
            throw new IllegalArgumentException("Agrega al menos una ONU al detalle");
        }
        java.util.Set<Long> vistos = new java.util.HashSet<>();
        for (OnuOperacionRequest.Item item : req.getItems()) {
            if (item.getOnuId() != null && !vistos.add(item.getOnuId())) {
                throw new IllegalArgumentException("La ONU " + item.getOnuId() + " está repetida en el detalle");
            }
        }
        return req.getItems();
    }

    private String exigirTexto(String valor, String mensaje) {
        if (valor == null || valor.trim().isEmpty()) throw new IllegalArgumentException(mensaje);
        return valor.trim();
    }

    private void fallarSiHayErrores(List<String> errores) {
        if (!errores.isEmpty()) throw new IllegalArgumentException(String.join("; ", errores));
    }

    private String texto(String valor) {
        return valor == null ? "" : valor;
    }

    private String etiqueta(Onu onu) {
        return "ONU " + onu.getId() + " (" + texto(onu.getSerial()) + ")";
    }

    private String unir(String a, String b) {
        boolean sinA = a == null || a.trim().isEmpty();
        boolean sinB = b == null || b.trim().isEmpty();
        if (sinA && sinB) return null;
        if (sinA) return b.trim();
        if (sinB) return a.trim();
        return a.trim() + ". " + b.trim();
    }

    private OnuMovimiento movimiento(OnuOperacionRequest req, Onu onu, String tipo, String anterior, String nuevo,
                                     String usuario, String almacen, String detalle) {
        OnuMovimiento m = new OnuMovimiento();
        m.setOnu(onu);
        m.setFecha(req.getFecha() == null ? LocalDateTime.now() : req.getFecha().atTime(LocalTime.now()));
        m.setTipo(tipo);
        m.setEstadoAnterior(anterior);
        m.setEstadoNuevo(nuevo);
        m.setUsuario(usuario);
        m.setAlmacen(almacen);
        m.setCargo("RECOJO".equals(tipo) ? "Técnico" : req.getCargo());
        m.setDetalle(detalle);
        return m;
    }
}