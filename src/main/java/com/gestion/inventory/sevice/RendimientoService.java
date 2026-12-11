package com.gestion.inventory.sevice;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.stereotype.Service;

@Service
public class RendimientoService {

    public static final int CAPACIDAD = 1000;
    public static final long UMBRAL_MS = 2000;

    private final long[] buffer = new long[CAPACIDAD];
    private int siguiente = 0;
    private int cantidad = 0;

    public synchronized void registrar(long duracionMs) {
        buffer[siguiente] = duracionMs;
        siguiente = (siguiente + 1) % CAPACIDAD;
        if (cantidad < CAPACIDAD) cantidad++;
    }

    public Map<String, Object> resumen() {
        long[] copia;
        synchronized (this) {
            copia = Arrays.copyOf(buffer, cantidad);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        int n = copia.length;
        if (n == 0) {
            res.put("muestras", 0);
            res.put("promedioMs", 0.0);
            res.put("p95Ms", 0L);
            res.put("maximoMs", 0L);
            res.put("porcentajeBajo2s", 0.0);
            res.put("lentas", 0);
            return res;
        }
        Arrays.sort(copia);
        long suma = 0;
        int bajo = 0;
        for (long d : copia) {
            suma += d;
            if (d <= UMBRAL_MS) bajo++;
        }
        int indiceP95 = (int) Math.ceil(0.95 * n) - 1;
        res.put("muestras", n);
        res.put("promedioMs", Math.round(suma * 100.0 / n) / 100.0);
        res.put("p95Ms", copia[Math.max(indiceP95, 0)]);
        res.put("maximoMs", copia[n - 1]);
        res.put("porcentajeBajo2s", Math.round(bajo * 10000.0 / n) / 100.0);
        res.put("lentas", n - bajo);
        return res;
    }
}
