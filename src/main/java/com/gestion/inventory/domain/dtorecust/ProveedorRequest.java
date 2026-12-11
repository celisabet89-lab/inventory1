package com.gestion.inventory.domain.dtorecust;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ProveedorRequest {
    String empresa;
    String pais;
    String contacto;
    String email;
    String telefono;
    String ciNit;
    String direccion;
    String estado;
    String observaciones;
    Long profileId;
    Long idLugarVenta;
}