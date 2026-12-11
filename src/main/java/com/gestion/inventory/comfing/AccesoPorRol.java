package com.gestion.inventory.comfing;

import java.util.List;

import com.gestion.inventory.comfing.SesionService.Rol;
public final class AccesoPorRol {

    private AccesoPorRol() {}

    private static final List<String> CONSULTA_TECNICO = List.of(
            "/api/product", "/api/categoria", "/api/unidad_medida", "/api/existing", "/api/movements",
            "/api/onu", "/api/onu-operaciones", "/api/cliente-onu", "/api/tipo-cliente-onu",
            "/api/marca-onu", "/api/modelo-onu", "/api/materiales-tecnico", "/api/servicio-cliente", "/api/uso-material",
            "/api/producto-proveedor");

    private static final List<String> CONSULTA_OTRO = List.of(
            "/api/product", "/api/categoria", "/api/unidad_medida");

    private static boolean bajo(String ruta, String base) {
        return ruta.equals(base) || ruta.startsWith(base + "/");
    }

    private static boolean bajoAlguno(String ruta, List<String> bases) {
        for (String b : bases) if (bajo(ruta, b)) return true;
        return false;
    }

    public static boolean permitido(Rol rol, String metodo, String ruta) {
        String m = metodo.toUpperCase();
        boolean lectura = m.equals("GET") || m.equals("HEAD");

        switch (rol) {
            case ADMIN:
                return true;

            case ENCARGADO:
                if (bajo(ruta, "/api/backup")) return false;
                if (bajo(ruta, "/api/user") || bajo(ruta, "/api/rol")) return lectura;
                return true;

            case TECNICO:
                if (lectura) return bajoAlguno(ruta, CONSULTA_TECNICO);
                if (bajo(ruta, "/api/materiales-tecnico")) {
                    return m.equals("PUT") && !ruta.contains("/devolucion/");
                }
                if (bajo(ruta, "/api/onu-operaciones")) return m.equals("POST");
                if (bajo(ruta, "/api/cliente-onu")) return m.equals("POST") || m.equals("PUT") || m.equals("PATCH");
                if (bajo(ruta, "/api/servicio-cliente")) return m.equals("POST") || m.equals("PUT");
                return false;

            default:
                return lectura && bajoAlguno(ruta, CONSULTA_OTRO);
        }
    }
}