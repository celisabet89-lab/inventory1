package com.gestion.inventory.useCase.product;

import com.gestion.inventory.domain.Categoria;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.domain.UnidadMedida;
import com.gestion.inventory.domain.dtorecust.ProductRequest;
import com.gestion.inventory.repository.CategoriaRepository;
import com.gestion.inventory.repository.ProductRepository;
import com.gestion.inventory.repository.UnidadMedidaRepository;
import com.gestion.inventory.exception.ValidacionException;
import com.gestion.inventory.sevice.HistorialPrecioService;
import com.gestion.inventory.sevice.StockSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CreateProduct {
    @Autowired
    ProductRepository productRepository;
    @Autowired
    CategoriaRepository categoriaRepository;
    @Autowired
    UnidadMedidaRepository unidadMedidaRepository;
    @Autowired
    StockSyncService stockSync;
    @Autowired
    HistorialPrecioService historial;

    @Transactional
    public Product execute(ProductRequest request) {
        Categoria categoria = null;
        if (request.getCategoria() != null) {
            categoria = categoriaRepository.findById(request.getCategoria())
                    .orElseThrow(() -> new RuntimeException("Categoría no encontrada con ID: " + request.getCategoria()));
        }

        UnidadMedida unidadMedida = null;
        if (request.getUnidadMedida() != null) {
            unidadMedida = unidadMedidaRepository.findById(request.getUnidadMedida())
                    .orElseThrow(() -> new RuntimeException("Unidad de medida no encontrada con ID: " + request.getUnidadMedida()));
        }

        ValidadorProducto.validar(request.getMarca(), request.getTipoProducto(),
                request.getLongitud(), request.getGrosor(), unidadMedida);

        Product product = new Product();
        product.setArticulo(request.getArticulo());
        product.setDescripcion(request.getDescripcion());
        product.setUnidad(0);
        product.setFoto(request.getFoto());
        product.setPrecio(request.getPrecio());
        product.setCodigoBarras(request.getCodigoBarras());
        product.setMarca(request.getMarca().trim());
        product.setTipoProducto(request.getTipoProducto().trim());
        product.setLongitud(request.getLongitud());
        product.setGrosor(request.getGrosor());
        product.setCostoCompra(request.getCostoCompra());
        product.setCategoria(categoria);
        product.setUnidadMedida(unidadMedida);

        Product guardado = productRepository.save(product);
        stockSync.desdeProducto(guardado);
        historial.registrar(guardado, null, "COSTO", null, guardado.getCostoCompra());
        historial.registrar(guardado, null, "VENTA", null, guardado.getPrecio());
        return guardado;
    }
}