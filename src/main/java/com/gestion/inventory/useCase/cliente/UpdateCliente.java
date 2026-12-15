package com.gestion.inventory.useCase.cliente;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.gestion.inventory.domain.Cliente;
import com.gestion.inventory.domain.LugarVenta;
import com.gestion.inventory.domain.dtorecust.ClienteRequest;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.ClienteRepository;
import com.gestion.inventory.repository.Lugarventarepository;
import com.gestion.inventory.sevice.IClienteService;
import com.gestion.inventory.sevice.ValidadorClienteDuplicado;

@Service
public class UpdateCliente {

    @Autowired private IClienteService clienteService;
    @Autowired private Lugarventarepository lugarventarepository;
    @Autowired private ClienteRepository clienteRepository;
    @Autowired private ValidadorClienteDuplicado validadorDuplicados;

    @Transactional
    public Cliente execute(Long id, ClienteRequest request) {
        Cliente cliente = clienteRepository.findById(id)
                .orElseThrow(() -> new ValidacionException("Cliente no encontrado con ID: " + id));

        if (request.getNombre() != null) cliente.setNombre(request.getNombre());
        if (request.getApellido() != null) cliente.setApellido(request.getApellido());
        if (request.getCi() != null) cliente.setCi(request.getCi());
        if (request.getDireccion() != null) cliente.setDireccion(request.getDireccion());
        if (request.getEstado() != null) cliente.setEstado(request.getEstado());
        if (request.getFechaRegistro() != null) cliente.setFechaRegistro(request.getFechaRegistro());
        if (request.getGmail() != null) cliente.setGmail(request.getGmail());
        if (request.getTelefono() != null) cliente.setTelefono(request.getTelefono());
        if (request.getZona() != null) cliente.setZona(request.getZona());
        if (request.getObservaciones() != null) cliente.setObservaciones(request.getObservaciones());

        if (request.getIdLugarVenta() != null) {
            LugarVenta lugarVenta = lugarventarepository.findById(request.getIdLugarVenta())
                    .orElseThrow(() -> new ValidacionException(
                            "Lugar de venta no encontrado con ID: " + request.getIdLugarVenta()));
            cliente.setLugarVenta(lugarVenta);
        }

        validadorDuplicados.validar(cliente, id);
        return clienteService.save(cliente);
    }
}
