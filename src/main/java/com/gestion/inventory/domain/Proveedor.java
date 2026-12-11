package com.gestion.inventory.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDate;

@Getter
@Setter
@Entity
@Table(name = "proveedores")
public class Proveedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_proveedor")
    Long idProveedor;
    String empresa;
    String pais;
    String contacto;
    String email;
    String telefono;
    String ciNit;
    String direccion;
    @Column(name = "estado")
    String estado = "ACTIVO";
    String observaciones;
    @Column(name = "fecha_registro")
    LocalDate fechaRegistro;
    @JsonIgnore
    @Column(name = "pedidos_json", columnDefinition = "LONGTEXT")
    String pedidosJson;
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "lugar_venta_id")
    @com.fasterxml.jackson.annotation.JsonIgnoreProperties({"hibernateLazyInitializer", "handler", "clientes"})
    LugarVenta lugarVenta;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id")
    Profile profile;
    @PrePersist
    protected void onCreate() {
        this.fechaRegistro = LocalDate.now();
        if (this.estado == null) {
            this.estado = "ACTIVO";
        }
    }
}