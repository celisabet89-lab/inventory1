package com.gestion.inventory.comfing;

import java.io.IOException;
import java.util.Set;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.gestion.inventory.sevice.AuditoriaService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class AuditoriaFilter extends OncePerRequestFilter {

    private static final Set<String> METODOS = Set.of("POST", "PUT", "PATCH", "DELETE");

    @Autowired SesionService sesiones;
    @Autowired AuditoriaService auditoria;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String ruta = req.getRequestURI();
        String metodo = req.getMethod() == null ? "" : req.getMethod().toUpperCase();

        boolean login = "POST".equals(metodo) && ruta.equals("/api/auth/login");
        boolean auditable = login || (ruta.startsWith("/api/") && METODOS.contains(metodo)
                && !ruta.equals("/api/auditoria") && !ruta.startsWith("/api/auditoria/"));
        if (!auditable) {
            chain.doFilter(req, res);
            return;
        }

        String cab = req.getHeader("Authorization");
        String token = (cab != null && cab.startsWith("Bearer ")) ? cab.substring(7).trim() : null;
        SesionService.Sesion s = sesiones.obtener(token);

        try {
            chain.doFilter(req, res);
        } finally {
            try {
                String usuario = s != null ? s.email() : "anónimo";
                String cargo = s != null && s.rol() != null ? s.rol().name() : null;
                int estado = res.getStatus();
                String detalle = login
                        ? (estado < 400 ? "Inicio de sesión correcto" : "Inicio de sesión fallido")
                        : null;
                auditoria.registrar(usuario, cargo, metodo, ruta, estado, ip(req), detalle);
            } catch (Exception e) {
                logger.error("No se pudo auditar la petición " + metodo + " " + ruta, e);
            }
        }
    }

    private static String ip(HttpServletRequest req) {
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) return xff.split(",")[0].trim();
        return req.getRemoteAddr();
    }
}
