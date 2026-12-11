package com.gestion.inventory.domain.dtorecust;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
@Getter
@Setter
public class ServicioClienteRequests {
    Long id;
    Long clienteId;
    String tipo;
    LocalDate fecha;
    String tecnico;
    String detalle;
    String barrio;
    Long onuId;
    String onuSerie;
    String onuMarca;
    String onuModelo;
    Long onuAnteriorId;
    String onuAnteriorSerie;
    String registradoPor;
    LocalDateTime registradoEn;
}
