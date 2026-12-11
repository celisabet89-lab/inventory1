package com.gestion.inventory.comfing;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.gestion.inventory.sevice.RendimientoService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 5)
public class RendimientoFilter extends OncePerRequestFilter {

    @Autowired RendimientoService rendimiento;

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String ruta = req.getRequestURI();
        if (!ruta.startsWith("/api/")) {
            chain.doFilter(req, res);
            return;
        }
        long inicio = System.nanoTime();
        try {
            chain.doFilter(req, res);
        } finally {
            long ms = (System.nanoTime() - inicio) / 1_000_000L;
            rendimiento.registrar(ms);
            if (ms > RendimientoService.UMBRAL_MS) {
                logger.warn("Petición lenta: " + req.getMethod() + " " + ruta + " tardó " + ms
                        + " ms (límite " + RendimientoService.UMBRAL_MS + " ms)");
            }
        }
    }
}
