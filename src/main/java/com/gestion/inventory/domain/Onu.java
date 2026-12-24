package com.gestion.inventory.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

@Entity
@Getter
@Setter
public class Onu {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    String marca;
    String modelo;
    String serial;
    String mac;
    String observaciones;
    String estado;
    Long contrato;
    String codigoQR;
    String tipoPortador;
    String portador;
    String almacen;
    String instaladaPor;
    String recojoTecnico;
    LocalDate recojoFecha;
    String recojoObservaciones;
    LocalDate fechaRegistro;

    @ManyToOne
    @JoinColumn(name = "clienteId")
    private Cliente cliente;
    @ManyToOne
    @JoinColumn(name = "productId")
    private Product product;
    @PrePersist
    protected void onCreate() {
        if (fechaRegistro == null) fechaRegistro = LocalDate.now();
        aplicarAlmacenAutomatico();
    }
    @PreUpdate
    protected void onUpdate() {
        aplicarAlmacenAutomatico();
    }
    @PostLoad
    protected void onLoad() {
        aplicarAlmacenAutomatico();
    }
    public void aplicarAlmacenAutomatico() {
        if (estado == null) return;
        switch (estado.trim()) {
            case "Disponible" -> almacen = "Almacén Principal";
            case "Mantenimiento", "En Reparación", "Observado" -> almacen = "Almacén de Mantenimiento";
            case "Defectuoso" -> almacen = "Almacén Defectuosos";
            case "Asignada", "Instalado" -> almacen = null;
            default -> { }
        }
    }
}
