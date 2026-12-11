package com.gestion.inventory.domain;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "pagos")
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long idPago;
    String codigoCompra;
    BigDecimal monto;
    LocalDateTime fecha;
    String formaPago;
    String observaciones;
    String proveedorNombre;
    @Column(length = 20)
    String estado;
    @Column(columnDefinition = "TEXT")
    String motivoAnulacion;
    LocalDateTime fechaAnulacion;

    @JsonIgnore
    @Column(columnDefinition = "LONGTEXT")
    String comprobante;
    String comprobanteNombre;

    @JsonProperty("tieneComprobante")
    public boolean tieneComprobante() {
        return comprobante != null && !comprobante.isEmpty();
    }

    @PrePersist
    protected void onCreate() {
        if (fecha == null) {
            fecha = LocalDateTime.now();
        }
        if (estado == null || estado.trim().isEmpty()) {
            estado = "ACTIVO";
        }
    }
}

