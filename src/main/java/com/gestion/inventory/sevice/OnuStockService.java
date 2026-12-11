package com.gestion.inventory.sevice;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gestion.inventory.domain.Categoria;
import com.gestion.inventory.domain.MarcaOnu;
import com.gestion.inventory.domain.ModeloOnu;
import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.Onu;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.UnidadMedida;
import com.gestion.inventory.repository.CategoriaRepository;
import com.gestion.inventory.repository.MarcaOnuRepository;
import com.gestion.inventory.repository.ModeloOnuRepository;
import com.gestion.inventory.repository.MovementsRepository;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.repository.UnidadMedidaRepository;

@Service
public class OnuStockService {

    private static final String CATEGORIA = "onus";
    private static final String UNIDAD_ABREV = "UND";
    private static final String UNIDAD_NOMBRE = "Unidad";

    @Autowired ProductRepository productRepository;
    @Autowired CategoriaRepository categoriaRepository;
    @Autowired UnidadMedidaRepository unidadMedidaRepository;
    @Autowired StockSyncService stockSync;
    @Autowired MarcaOnuRepository marcaRepository;
    @Autowired ModeloOnuRepository modeloRepository;
    @Autowired MovementsRepository movementsRepository;

    private String limpiar(String s) {
        return s == null ? "" : s.trim();
    }

    public static boolean esProductoOnu(Product p) {
        if (p == null) return false;
        if (p.getTipoProducto() != null && p.getTipoProducto().trim().equalsIgnoreCase("ONU")) return true;
        String cat = p.getCategoria() == null || p.getCategoria().getNombre() == null ? "" : p.getCategoria().getNombre().trim();
        return cat.equalsIgnoreCase("ONU") || cat.equalsIgnoreCase(CATEGORIA);
    }

    private void resolverPendiente(Product p) {
        if (p == null) return;
        for (Movements m : movementsRepository.findByProductAndTipoAndEstadoRegistroOrderByFechaAsc(p, "ENTRADA", "PENDIENTE")) {
            if (!"ACTIVO".equalsIgnoreCase(m.getEstadoMovimiento() == null ? "ACTIVO" : m.getEstadoMovimiento())) continue;
            int hechas = (m.getCantidadRegistrada() == null ? 0 : m.getCantidadRegistrada()) + 1;
            m.setCantidadRegistrada(hechas);
            if (hechas >= (m.getCantidad() == null ? 0 : m.getCantidad())) m.setEstadoRegistro("REGISTRADA");
            movementsRepository.save(m);
            return;
        }
    }

    public static boolean disponible(String estado) {
        return estado != null && estado.trim().equalsIgnoreCase("Disponible");
    }

    public Product asegurar(String marca) {
        String nombre = limpiar(marca);
        if (nombre.isEmpty()) return null;
        Product existente = productRepository.findFirstByArticuloIgnoreCase(nombre).orElse(null);
        if (existente != null) return existente;
        Product p = new Product();
        p.setArticulo(nombre);
        p.setDescripcion(nombre);
        p.setUnidad(0);
        p.setPrecio(BigDecimal.ZERO);
        p.setCategoria(categoria());
        p.setUnidadMedida(unidad());
        return productRepository.save(p);
    }

    public Product sumar(String marca) {
        String nombre = limpiar(marca);
        if (nombre.isEmpty()) return null;
        Product p = productRepository.findFirstByArticuloIgnoreCase(nombre).orElse(null);
        if (p == null) {
            p = new Product();
            p.setArticulo(nombre);
            p.setDescripcion(nombre);
            p.setUnidad(0);
            p.setPrecio(BigDecimal.ZERO);
            p.setCategoria(categoria());
            p.setUnidadMedida(unidad());
        }
        p.setUnidad((p.getUnidad() == null ? 0 : p.getUnidad()) + 1);
        Product guardado = productRepository.save(p);
        stockSync.desdeProducto(guardado);
        return guardado;
    }

    public void restar(String marca) {
        String nombre = limpiar(marca);
        if (nombre.isEmpty()) return;
        productRepository.findFirstByArticuloIgnoreCase(nombre).ifPresent(p -> {
            int actual = p.getUnidad() == null ? 0 : p.getUnidad();
            p.setUnidad(Math.max(0, actual - 1));
            stockSync.desdeProducto(productRepository.save(p));
        });
    }

    public static String nombreProducto(String marca, String modelo) {
        String m = marca == null ? "" : marca.trim();
        String d = modelo == null ? "" : modelo.trim();
        return (m + " " + d).trim();
    }

    public ModeloOnu asegurarModelo(String marca, String modelo) {
        String mc = limpiar(marca);
        String md = limpiar(modelo);
        if (mc.isEmpty() || md.isEmpty()) return null;
        MarcaOnu marcaOnu = marcaRepository.findFirstByNombreIgnoreCase(mc).orElseGet(() -> {
            MarcaOnu nueva = new MarcaOnu();
            nueva.setNombre(mc);
            return marcaRepository.save(nueva);
        });
        return modeloRepository.findFirstByMarcaIdAndNombreIgnoreCase(marcaOnu.getId(), md).orElseGet(() -> {
            ModeloOnu nuevo = new ModeloOnu();
            nuevo.setMarca(marcaOnu);
            nuevo.setNombre(md);
            return modeloRepository.save(nuevo);
        });
    }

    private Categoria categoriaDe(Long categoriaId, String categoriaNombre) {
        if (categoriaId != null) {
            Categoria c = categoriaRepository.findById(categoriaId).orElse(null);
            if (c != null) return c;
        }
        String nombre = limpiar(categoriaNombre);
        if (!nombre.isEmpty()) {
            return categoriaRepository.findFirstByNombreIgnoreCase(nombre).orElseGet(() -> {
                Categoria c = new Categoria();
                c.setNombre(nombre);
                return categoriaRepository.save(c);
            });
        }
        Categoria porDefecto = categoriaRepository.findFirstByNombreIgnoreCase("ONU").orElse(null);
        if (porDefecto == null) porDefecto = categoriaRepository.findFirstByNombreIgnoreCase(CATEGORIA).orElse(null);
        if (porDefecto != null) return porDefecto;
        Categoria c = new Categoria();
        c.setNombre("ONU");
        return categoriaRepository.save(c);
    }

    public Product productoDe(Onu onu, Long categoriaId, String categoriaNombre) {
        String nombre = nombreProducto(onu.getMarca(), onu.getModelo());
        if (nombre.isEmpty()) return null;
        ModeloOnu modelo = asegurarModelo(onu.getMarca(), onu.getModelo());
        Product p = productRepository.findFirstByArticuloIgnoreCase(nombre).orElse(null);
        if (p == null) {
            p = new Product();
            p.setArticulo(nombre);
            p.setDescripcion(nombre + " (ONU)");
            p.setUnidad(0);
            p.setPrecio(BigDecimal.ZERO);
            p.setMarca(limpiar(onu.getMarca()));
            p.setModelo(limpiar(onu.getModelo()));
            p.setTipoProducto("ONU");
            p.setCategoria(categoriaDe(categoriaId, categoriaNombre));
            p.setUnidadMedida(unidad());
        } else {
            if (p.getMarca() == null || p.getMarca().isBlank()) p.setMarca(limpiar(onu.getMarca()));
            if (p.getModelo() == null || p.getModelo().isBlank()) p.setModelo(limpiar(onu.getModelo()));
            if (p.getTipoProducto() == null || p.getTipoProducto().isBlank()) p.setTipoProducto("ONU");
        }
        return productRepository.save(p);
    }

    public Product sumar(Onu onu, Long categoriaId, String categoriaNombre) {
        Product p = productoDe(onu, categoriaId, categoriaNombre);
        if (p == null) return null;
        p.setUnidad((p.getUnidad() == null ? 0 : p.getUnidad()) + 1);
        Product guardado = productRepository.save(p);
        stockSync.desdeProducto(guardado);
        resolverPendiente(guardado);
        return guardado;
    }

    public Product sumar(Onu onu) { return sumar(onu, null, null); }

    public Product asegurar(Onu onu, Long categoriaId, String categoriaNombre) {
        Product p = productoDe(onu, categoriaId, categoriaNombre);
        if (p != null) stockSync.desdeProducto(p);
        return p;
    }

    public Product asegurar(Onu onu) { return asegurar(onu, null, null); }

    public void restar(Onu onu) {
        Product p = onu.getProduct();
        if (p == null) p = productRepository.findFirstByArticuloIgnoreCase(nombreProducto(onu.getMarca(), onu.getModelo())).orElse(null);
        if (p == null) p = productRepository.findFirstByArticuloIgnoreCase(limpiar(onu.getMarca())).orElse(null);
        if (p == null) return;
        int actual = p.getUnidad() == null ? 0 : p.getUnidad();
        p.setUnidad(Math.max(0, actual - 1));
        stockSync.desdeProducto(productRepository.save(p));
    }

    private Categoria categoria() {
        return categoriaRepository.findFirstByNombreIgnoreCase(CATEGORIA).orElseGet(() -> {
            Categoria c = new Categoria();
            c.setNombre(CATEGORIA);
            return categoriaRepository.save(c);
        });
    }

    private UnidadMedida unidad() {
        return unidadMedidaRepository.findFirstByAbreviaturaIgnoreCase(UNIDAD_ABREV).orElseGet(() -> {
            UnidadMedida u = new UnidadMedida();
            u.setNombre(UNIDAD_NOMBRE);
            u.setAbreviatura(UNIDAD_ABREV);
            return unidadMedidaRepository.save(u);
        });
    }

    public void vincular(Onu onu, Product p) {
        if (p != null) onu.setProduct(p);
    }
}