package com.gestion.inventory.domain;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class UsoMaterial {
    Long id;
    Long asignacionId;
    Long tecnicoId;
    String tecnicoNombre;
    Long productoId;
    String producto;
    Integer cantidad;
    String tipo;
    Long clienteId;
    String clienteNombre;
    String clienteCi;
    Long clienteContrato;
    String zona;
    LocalDateTime fechaHora;
    String detalle;
}
