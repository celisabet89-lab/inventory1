package com.gestion.inventory.sevice;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.repository.OnuRepository;
import com.gestion.inventory.repository.ProductRepository;
@Component
public class OnuStockReconciler implements ApplicationRunner {

    @Autowired ProductRepository productRepository;
    @Autowired OnuRepository onuRepository;
    @Autowired StockSyncService stockSync;
    @Autowired OnuStockService stockService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<Onu> onus = onuRepository.findAll();
        for (Onu o : onus) {
            if (o.getMarca() == null || o.getMarca().isBlank()) continue;
            Product porMarca = productRepository.findFirstByArticuloIgnoreCase(o.getMarca().trim()).orElse(null);
            if (porMarca == null) porMarca = stockService.productoDe(o, null, null);
            if (porMarca != null && (o.getProduct() == null
                    || !porMarca.getIdProducto().equals(o.getProduct().getIdProducto()))) {
                o.setProduct(porMarca);
                onuRepository.save(o);
            }
        }
        for (Product p : productRepository.findAll()) {
            if (!OnuStockService.esProductoOnu(p)) continue;
            String nombre = p.getArticulo() == null ? "" : p.getArticulo().trim();
            long disponibles = onus.stream()
                    .filter(o -> OnuStockService.disponible(o.getEstado()))
                    .filter(o -> o.getProduct() != null && p.getIdProducto() != null
                            && p.getIdProducto().equals(o.getProduct().getIdProducto()))
                    .count();
            if (p.getUnidad() == null || p.getUnidad() != (int) disponibles) {
                p.setUnidad((int) disponibles);
                stockSync.desdeProducto(productRepository.save(p));
            }
        }
    }
}
