package com.gestion.inventory.useCase.product;

import java.math.BigDecimal;

import com.gestion.inventory.domain.UnidadMedida;

final class ValidadorProducto {
    private ValidadorProducto() {}

    static boolean esMetro(UnidadMedida u) {
        if (u == null) return false;
        String n = u.getNombre() == null ? "" : u.getNombre().trim().toLowerCase();
        String a = u.getAbreviatura() == null ? "" : u.getAbreviatura().trim().toLowerCase();
        return n.startsWith("metro") || n.equals("m") || a.equals("m") || a.equals("mt") || a.equals("mts");
    }

    static void validar(String marca, String tipo, BigDecimal longitud, BigDecimal grosor, UnidadMedida unidad) {
    }
}
