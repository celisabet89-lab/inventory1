package com.gestion.inventory.domain;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class DevolucionMaterial {
    Long id;
    Long asignacionId;
    Long tecnicoId;
    String tecnicoNombre;
    Long productoId;
    String producto;
    Integer cantidad;
    String estado;
    String devueltoPor;
    LocalDateTime fechaDevolucion;
    String validadoPor;
    LocalDateTime fechaValidacion;
    String motivo;
}
