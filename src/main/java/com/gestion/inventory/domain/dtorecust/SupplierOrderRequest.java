package com.gestion.inventory.domain.dtorecust;

import lombok.Getter;
import lombok.Setter;

@Getter @Setter
public class SupplierOrderRequest {
    Long   alertId;
    String supplierEmail;
    String supplierName;
    String productoNombre;
    Integer cantidadPedida;
    String  observaciones;
    String  solicitadoPor;
}