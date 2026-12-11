package com.gestion.inventory.domain;

import java.time.LocalDate;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "cliente_onu")
public class ClienteOnu {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String nombre;
    String ci;
    String celular;
    String direccion;
    @Column(length = 500)
    String ubicacion;
    LocalDate fechaNacimiento;
    Long numeroContrato;
    LocalDate fechaRegistro;

    @Column(length = 10)
    String estado = "ACTIVO";

    @JsonIgnore
    @Column(name = "historial_json", columnDefinition = "LONGTEXT")
    String historialJson;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "tipo_cliente_id")
    TipoClienteOnu tipoCliente;

    @PrePersist
    protected void onCreate() {
        if (fechaRegistro == null) fechaRegistro = LocalDate.now();
    }
}
