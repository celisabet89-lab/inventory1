package com.gestion.inventory.useCase.cliente;

import java.time.LocalDate;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gestion.inventory.domain.Cliente;
import com.gestion.inventory.domain.LugarVenta;
import com.gestion.inventory.domain.dtorecust.ClienteRequest;
import com.gestion.inventory.repository.Lugarventarepository;
import com.gestion.inventory.sevice.IClienteService;
import com.gestion.inventory.sevice.ValidadorClienteDuplicado;

@Service
public class CreateCliente {

    @Autowired private IClienteService clienteService;
    @Autowired private Lugarventarepository lugarventarepository;
    @Autowired private ValidadorClienteDuplicado validadorDuplicados;

    public Cliente execute(ClienteRequest request) {
        if (request.getTelefono() == null) {
            throw new com.gestion.inventory.exception.ValidacionException(
                    "El teléfono o celular del cliente es obligatorio");
        }

        LugarVenta lugarVenta = null;
        if (request.getIdLugarVenta() != null) {
            lugarVenta = lugarventarepository.findById(request.getIdLugarVenta())
                    .orElseThrow(() -> new RuntimeException(
                            "Lugar de venta no encontrado con ID: " + request.getIdLugarVenta()));
        }

        Cliente cliente = new Cliente();
        cliente.setNombre(request.getNombre());
        cliente.setApellido(request.getApellido());
        cliente.setGmail(request.getGmail());
        cliente.setTelefono(request.getTelefono());
        cliente.setDireccion(request.getDireccion());
        cliente.setCi(request.getCi());
        cliente.setZona(request.getZona());
        cliente.setEstado(request.getEstado() != null ? request.getEstado() : "ACTIVO");
        cliente.setObservaciones(request.getObservaciones());
        cliente.setFechaRegistro(LocalDate.now());
        cliente.setLugarVenta(lugarVenta);

        validadorDuplicados.validar(cliente, null);
        return clienteService.save(cliente);
    }
}
