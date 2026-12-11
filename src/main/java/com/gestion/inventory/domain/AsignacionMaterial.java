package com.gestion.inventory.domain;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
@Table(name = "asignacion_material")
public class AsignacionMaterial {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    LocalDateTime fecha;
    Long tecnicoId;
    String tecnicoNombre;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "producto_id")
    @JsonIgnoreProperties({"hibernateLazyInitializer", "handler"})
    Product producto;

    Integer cantidad;
    Integer cantidadUsada = 0;
    Integer cantidadDevuelta = 0;
    Integer cantidadPorValidar = 0;
    @Column(length = 15)
    String estado;
    String destino;
    String asignadoPor;
    String cargoAsignador;
    LocalDateTime fechaCierre;
    LocalDateTime fechaConfirmacion;
    String confirmadoPor;
    @Column(columnDefinition = "TEXT")
    String bitacora;
    @JsonIgnore
    @Column(columnDefinition = "LONGTEXT")
    String usosJson;
    @JsonIgnore
    @Column(columnDefinition = "LONGTEXT")
    String devolucionesJson;

    static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    @Transient
    @JsonIgnore
    public List<UsoMaterial> getUsos() {
        try {
            if (usosJson == null || usosJson.isBlank()) return new ArrayList<>();
            return JSON.readValue(usosJson, new TypeReference<List<UsoMaterial>>() {});
        } catch (Exception e) { return new ArrayList<>(); }
    }

    @Transient
    @JsonIgnore
    public void setUsos(List<UsoMaterial> l) {
        try { this.usosJson = JSON.writeValueAsString(l == null ? new ArrayList<UsoMaterial>() : l); }
        catch (Exception e) { throw new IllegalStateException("No se pudo guardar el uso", e); }
    }

    @Transient
    @JsonIgnore
    public List<DevolucionMaterial> getDevoluciones() {
        try {
            if (devolucionesJson == null || devolucionesJson.isBlank()) return new ArrayList<>();
            return JSON.readValue(devolucionesJson, new TypeReference<List<DevolucionMaterial>>() {});
        } catch (Exception e) { return new ArrayList<>(); }
    }

    @Transient
    @JsonIgnore
    public void setDevoluciones(List<DevolucionMaterial> l) {
        try { this.devolucionesJson = JSON.writeValueAsString(l == null ? new ArrayList<DevolucionMaterial>() : l); }
        catch (Exception e) { throw new IllegalStateException("No se pudo guardar la devolución", e); }
    }

    @PrePersist
    protected void onCreate() {
        if (fecha == null) fecha = LocalDateTime.now();
        if (cantidadUsada == null) cantidadUsada = 0;
        if (cantidadDevuelta == null) cantidadDevuelta = 0;
        if (cantidadPorValidar == null) cantidadPorValidar = 0;
        if (estado == null) estado = "ASIGNADO";
    }
    @Transient
    public int getPendiente() {
        return (cantidad == null ? 0 : cantidad)
                - (cantidadUsada == null ? 0 : cantidadUsada)
                - (cantidadDevuelta == null ? 0 : cantidadDevuelta)
                - (cantidadPorValidar == null ? 0 : cantidadPorValidar);
    }
}