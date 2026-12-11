package com.gestion.inventory.useCase.onu;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.OnuMovimiento;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.OnuMovimientoRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import com.gestion.inventory.domain.dtorecust.OnuRequest;
import com.gestion.inventory.sevice.IOnuservice;
import com.gestion.inventory.sevice.OnuStockService;

@Service
public class UpdateOnu {
    @Autowired
    IOnuservice onuservice;
    @Autowired
    OnuStockService stockService;
    @Autowired
    OnuMovimientoRepository movimientoRepository;

    private static String t(String v) { return v == null ? "" : v.trim(); }

    private static void cambio(List<String> cambios, String campo, String antes, String despues) {
        if (!Objects.equals(t(antes), t(despues))) cambios.add(campo + ": " + (t(antes).isEmpty() ? "—" : t(antes)) + " → " + (t(despues).isEmpty() ? "—" : t(despues)));
    }

    @Transactional
    public Onu execute(Long id, OnuRequest onuRequest){
        Onu onuUpdate=onuservice.getById(id);
        String marcaAnterior = onuUpdate.getMarca();
        String modeloAnterior = onuUpdate.getModelo();
        com.gestion.inventory.domain.Onu antes = new com.gestion.inventory.domain.Onu();
        antes.setMarca(marcaAnterior);
        antes.setModelo(modeloAnterior);
        antes.setProduct(onuUpdate.getProduct());
        boolean eraDisponible = OnuStockService.disponible(onuUpdate.getEstado());
        String estadoAnterior = onuUpdate.getEstado();
        String portadorAnterior = onuUpdate.getPortador();
        List<String> cambios = new ArrayList<>();
        cambio(cambios, "Marca", onuUpdate.getMarca(), onuRequest.getMarca());
        cambio(cambios, "Modelo", onuUpdate.getModelo(), onuRequest.getModelo());
        cambio(cambios, "Serie", onuUpdate.getSerial(), onuRequest.getSerial());
        cambio(cambios, "MAC", onuUpdate.getMac(), onuRequest.getMac());
        cambio(cambios, "Observaciones", onuUpdate.getObservaciones(), onuRequest.getObservaciones());
        String estadoNuevo = t(onuRequest.getEstado());
        if ((estadoNuevo.equalsIgnoreCase("Asignada") || estadoNuevo.equalsIgnoreCase("Instalado")) && t(onuRequest.getPortador()).isEmpty())
            throw new ValidacionException("Una ONU " + estadoNuevo.toLowerCase() + " debe tener un responsable.");
        onuUpdate.setMarca(onuRequest.getMarca());
        onuUpdate.setModelo(onuRequest.getModelo());
        onuUpdate.setSerial(onuRequest.getSerial());
        onuUpdate.setMac(onuRequest.getMac());
        onuUpdate.setObservaciones(onuRequest.getObservaciones());
        onuUpdate.setEstado(onuRequest.getEstado());
        onuUpdate.setContrato(onuRequest.getContrato());
        onuUpdate.setCodigoQR(onuRequest.getCodigoQR());
        onuUpdate.setTipoPortador(onuRequest.getTipoPortador());
        onuUpdate.setPortador(onuRequest.getPortador());
        onuUpdate.setAlmacen(onuRequest.getAlmacen());
        onuUpdate.aplicarAlmacenAutomatico();
        boolean esDisponible = OnuStockService.disponible(onuUpdate.getEstado());
        boolean mismaMarca = OnuStockService.nombreProducto(marcaAnterior, modeloAnterior)
                .equalsIgnoreCase(OnuStockService.nombreProducto(onuRequest.getMarca(), onuRequest.getModelo()));
        if (eraDisponible != esDisponible || !mismaMarca) {
            if (eraDisponible) stockService.restar(antes);
            stockService.vincular(onuUpdate, esDisponible
                    ? stockService.sumar(onuUpdate, onuRequest.getCategoriaId(), onuRequest.getCategoriaNombre())
                    : stockService.asegurar(onuUpdate, onuRequest.getCategoriaId(), onuRequest.getCategoriaNombre()));
        }
        Onu guardada = onuservice.save(onuUpdate);

        boolean cambioEstado = !t(estadoAnterior).equalsIgnoreCase(t(guardada.getEstado()));
        boolean cambioResp = !t(portadorAnterior).equalsIgnoreCase(t(guardada.getPortador()));
        if (cambioEstado || cambioResp) {
            OnuMovimiento m = new OnuMovimiento();
            m.setOnu(guardada);
            m.setTipo("CAMBIO_ESTADO");
            m.setEstadoAnterior(estadoAnterior);
            m.setEstadoNuevo(guardada.getEstado());
            m.setUsuario(onuRequest.getRegistradoPor());
            m.setCargo(onuRequest.getCargoRegistro());
            m.setAlmacen(guardada.getAlmacen());
            List<String> d = new ArrayList<>();
            if (cambioResp) d.add("Responsable: " + (t(portadorAnterior).isEmpty() ? "—" : t(portadorAnterior)) + " → " + (t(guardada.getPortador()).isEmpty() ? "—" : t(guardada.getPortador())));
            if (!t(onuRequest.getObservaciones()).isEmpty() && cambioEstado) d.add(t(onuRequest.getObservaciones()));
            m.setDetalle(d.isEmpty() ? null : String.join(". ", d));
            movimientoRepository.save(m);
        }
        if (!cambios.isEmpty()) {
            OnuMovimiento m = new OnuMovimiento();
            m.setOnu(guardada);
            m.setTipo("EDICION");
            m.setEstadoAnterior(estadoAnterior);
            m.setEstadoNuevo(guardada.getEstado());
            m.setUsuario(onuRequest.getRegistradoPor());
            m.setCargo(onuRequest.getCargoRegistro());
            m.setDetalle(String.join("; ", cambios));
            movimientoRepository.save(m);
        }
        return guardada;
    }
}