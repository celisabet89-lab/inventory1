package com.gestion.inventory.useCase.product;

import com.gestion.inventory.domain.Categoria;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.UnidadMedida;
import com.gestion.inventory.domain.dtorecust.ProductRequest;
import com.gestion.inventory.repository.CategoriaRepository;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.repository.UnidadMedidaRepository;
import com.gestion.inventory.sevice.HistorialPrecioService;
import com.gestion.inventory.sevice.StockSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateProduc {

    @Autowired
    ProductRepository productoRepository;
    @Autowired
    CategoriaRepository categoriaRepository;
    @Autowired
    UnidadMedidaRepository unidadMedidaRepository;
    @Autowired
    StockSyncService stockSync;
    @Autowired
    HistorialPrecioService historial;

    @Transactional
    public Product execute(Long id, ProductRequest request) {
        Product producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product no encontrado con ID: " + id));

        if (request.getArticulo() != null) producto.setArticulo(request.getArticulo());
        if (request.getDescripcion() != null) producto.setDescripcion(request.getDescripcion());
        java.math.BigDecimal precioAntes = producto.getPrecio();
        if (request.getPrecio() != null) producto.setPrecio(request.getPrecio());
        if (request.getFoto() != null) producto.setFoto(request.getFoto());
        if (request.getCodigoBarras() != null) producto.setCodigoBarras(request.getCodigoBarras());
        if (request.getCategoria() != null) {
            Categoria categoria = categoriaRepository.findById(request.getCategoria())
                    .orElseThrow(() -> new RuntimeException("Categoría no encontrada con ID: " + request.getCategoria()));
            producto.setCategoria(categoria);
        }
        if (request.getUnidadMedida() != null) {
            UnidadMedida unidadMedida = unidadMedidaRepository.findById(request.getUnidadMedida())
                    .orElseThrow(() -> new RuntimeException("Unidad de medida no encontrada con ID: " + request.getUnidadMedida()));
            producto.setUnidadMedida(unidadMedida);
        }

        Product guardado = productoRepository.save(producto);
        historial.registrar(guardado, null, "VENTA", precioAntes, guardado.getPrecio());
        stockSync.desdeProducto(guardado);
        return guardado;
    }
}