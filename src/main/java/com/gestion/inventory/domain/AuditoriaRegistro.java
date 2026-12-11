package com.gestion.inventory.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Immutable;

import java.time.LocalDateTime;
@Getter
@Setter
@Entity
@Immutable
@Table(name = "auditoria")
public class AuditoriaRegistro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(updatable = false)
    Long id;
    @Column(updatable = false)
    LocalDateTime fecha;
    @Column(updatable = false)
    String usuario;
    @Column(updatable = false)
    String cargo;
    @Column(length = 10, updatable = false)
    String metodo;
    @Column(length = 500, updatable = false)
    String ruta;
    @Column(updatable = false)
    Integer estadoHttp;
    @Column(length = 64, updatable = false)
    String ip;
    @Column(columnDefinition = "TEXT", updatable = false)
    String detalle;
    @Column(length = 64, updatable = false)
    String hashAnterior;
    @Column(length = 64, updatable = false)
    String hash;
}
