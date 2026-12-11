package com.gestion.inventory.useCase.proveedor;

import com.gestion.inventory.domain.LugarVenta;
import com.gestion.inventory.domain.Proveedor;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.repository.Lugarventarepository;
import com.gestion.inventory.domain.dtorecust.ProveedorRequest;
import com.gestion.inventory.sevice.IProveedorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UpdateProveedor {

    @Autowired
    private IProveedorService proveedorService;

    @Autowired
    private Lugarventarepository lugarventarepository;

    public Proveedor execute(Long idProveedor, ProveedorRequest request) {
        Proveedor proveedorUpdate = proveedorService.getById(idProveedor);
        if (proveedorUpdate == null) {
            throw new IllegalArgumentException("Proveedor no encontrado con ID: " + idProveedor);}
        if (request.getEmpresa() != null && !request.getEmpresa().trim().isEmpty()) {
            proveedorUpdate.setEmpresa(request.getEmpresa());}
        if (request.getPais() != null) {
            proveedorUpdate.setPais(request.getPais());}
        if (request.getContacto() != null && !request.getContacto().trim().isEmpty()) {
            proveedorUpdate.setContacto(request.getContacto());}
        if (request.getEmail() != null && !request.getEmail().trim().isEmpty()) {
            proveedorUpdate.setEmail(request.getEmail());}
        if (request.getTelefono() != null) {
            String tel = request.getTelefono().trim();
            boolean teniaTelefono = proveedorUpdate.getTelefono() != null && !proveedorUpdate.getTelefono().trim().isEmpty();
            if (tel.isEmpty() && teniaTelefono) {
                throw new ValidacionException("El teléfono o celular del proveedor es obligatorio");
            }
            proveedorUpdate.setTelefono(tel);
        }

        if (request.getIdLugarVenta() != null) {
            LugarVenta lv = lugarventarepository.findById(request.getIdLugarVenta())
                    .orElseThrow(() -> new ValidacionException("Lugar de venta no encontrado"));
            proveedorUpdate.setLugarVenta(lv);
        }

        if (request.getCiNit() != null && !request.getCiNit().trim().isEmpty()) {
            proveedorUpdate.setCiNit(request.getCiNit());
        }

        if (request.getDireccion() != null && !request.getDireccion().trim().isEmpty()) {
            proveedorUpdate.setDireccion(request.getDireccion());
        }

        if (request.getEstado() != null && !request.getEstado().trim().isEmpty()) {
            proveedorUpdate.setEstado(request.getEstado());
        }

        if (request.getObservaciones() != null) {
            proveedorUpdate.setObservaciones(request.getObservaciones());
        }

        return proveedorService.save(proveedorUpdate);
    }
}