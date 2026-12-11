package com.gestion.inventory.useCase.onu;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.OnuMovimiento;
import com.gestion.inventory.domain.dtorecust.OnuRequest;
import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.MovementsRepository;
import com.gestion.inventory.repository.OnuMovimientoRepository;
import com.gestion.inventory.repository.OnuRepository;
import java.util.List;
import com.gestion.inventory.sevice.IOnuservice;
import com.gestion.inventory.sevice.OnuStockService;

@Service
public class CreateOnu {
    @Autowired
    IOnuservice onuservice;
    @Autowired
    OnuStockService stockService;
    @Autowired
    OnuMovimientoRepository movimientoRepository;
    @Autowired
    MovementsRepository movimientosStock;
    @Autowired
    OnuRepository onuRepository;

    private static boolean reRegistrable(String estado) {
        String e = estado == null ? "" : estado.trim();
        return e.equalsIgnoreCase("Recogido") || e.equalsIgnoreCase("Defectuoso") || e.equalsIgnoreCase("Observado")
                || e.equalsIgnoreCase("Mantenimiento") || e.equalsIgnoreCase("En Reparación");
    }

    @Transactional
    public Onu execute(OnuRequest onuRequest){
        if (onuRequest.getSerial() == null || onuRequest.getSerial().isBlank())
            throw new ValidacionException("El número de serie de la ONU es obligatorio.");
        if (onuRequest.getMarca() == null || onuRequest.getMarca().isBlank())
            throw new ValidacionException("La marca de la ONU es obligatoria.");
        String serial = onuRequest.getSerial().trim();
        Onu onu = null;
        List<Onu> previas = onuRepository.findBySerialIgnoreCaseOrderByIdDesc(serial);
        for (Onu previa : previas) {
            if (!reRegistrable(previa.getEstado()))
                throw new ValidacionException("La ONU con serie " + serial + " ya está registrada y está en estado "
                        + previa.getEstado() + ". Si ya no está en uso, retírala o cambia su estado antes de registrarla de nuevo.");
        }
        boolean reRegistro = !previas.isEmpty();
        if (reRegistro) {
            onu = previas.get(0);
            onu.setCliente(null);
        } else {
            onu = new Onu();
        }
        onu.setMarca(onuRequest.getMarca());
        onu.setModelo(onuRequest.getModelo());
        onu.setSerial(serial);
        onu.setMac(onuRequest.getMac());
        onu.setObservaciones(onuRequest.getObservaciones());
        onu.setEstado(onuRequest.getEstado());
        onu.setContrato(onuRequest.getContrato());
        onu.setCodigoQR(onuRequest.getCodigoQR());
        onu.setTipoPortador(onuRequest.getTipoPortador());
        onu.setPortador(onuRequest.getPortador());
        onu.setAlmacen(onuRequest.getAlmacen());
        onu.aplicarAlmacenAutomatico();
        if (onu.getAlmacen() != null && !onu.getAlmacen().isBlank()
                && (onu.getTipoPortador() == null || onu.getTipoPortador().isBlank())) {
            onu.setTipoPortador("Almacén");
            onu.setPortador(onu.getAlmacen());
        }
        boolean disponible = OnuStockService.disponible(onu.getEstado());
        Product producto = disponible
                ? stockService.sumar(onu, onuRequest.getCategoriaId(), onuRequest.getCategoriaNombre())
                : stockService.asegurar(onu, onuRequest.getCategoriaId(), onuRequest.getCategoriaNombre());
        stockService.vincular(onu, producto);
        Onu guardada = onuservice.save(onu);

        if (disponible && producto != null) {
            Movements mov = new Movements();
            mov.setProduct(producto);
            mov.setCantidad(1);
            mov.setTipo("INGRESO_ONU");
            mov.setResponsable(onuRequest.getRegistradoPor());
            mov.setObservaciones("Ingreso de ONU " + guardada.getSerial());
            movimientosStock.save(mov);
        }

        OnuMovimiento m = new OnuMovimiento();
        m.setOnu(guardada);
        m.setTipo("REGISTRO");
        m.setEstadoNuevo(guardada.getEstado());
        m.setUsuario(onuRequest.getRegistradoPor());
        m.setCargo(onuRequest.getCargoRegistro());
        m.setAlmacen(guardada.getAlmacen());
        m.setDetalle(reRegistro ? "ONU registrada de nuevo (se conserva el historial anterior)" : "ONU registrada en el sistema");
        movimientoRepository.save(m);
        return guardada;
    }
}