package com.gestion.inventory.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
@Table(name = "modelo_onu")
public class ModeloOnu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;
    String nombre;
    @Column(length = 255)
    String descripcion;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "marca_id")
    MarcaOnu marca;
}
