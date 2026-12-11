// useCase/producto/UpdateProduct.java (Versión Corregida)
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
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UpdateProduc {

    private final ProductRepository productoRepository;
    private final CategoriaRepository categoriaRepository;
    private final UnidadMedidaRepository unidadMedidaRepository;
    private final StockSyncService stockSync;
    private final HistorialPrecioService historial;

    @Transactional
    public Product execute(Long id, ProductRequest request) {
        Product producto = productoRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product no encontrado con ID: " + id));

        if (request.getArticulo() != null) producto.setArticulo(request.getArticulo());
        if (request.getDescripcion() != null) producto.setDescripcion(request.getDescripcion());
        java.math.BigDecimal precioAntes = producto.getPrecio();
        java.math.BigDecimal costoAntes = producto.getCostoCompra();
        if (request.getPrecio() != null) producto.setPrecio(request.getPrecio());
        if (request.getCostoCompra() != null) producto.setCostoCompra(request.getCostoCompra());
        if (request.getMarca() != null) producto.setMarca(request.getMarca().trim());
        if (request.getModelo() != null) producto.setModelo(request.getModelo());
        if (request.getTipoProducto() != null) producto.setTipoProducto(request.getTipoProducto().trim());
        if (request.getLongitud() != null) producto.setLongitud(request.getLongitud());
        if (request.getGrosor() != null) producto.setGrosor(request.getGrosor());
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

        ValidadorProducto.validar(producto.getMarca(), producto.getTipoProducto(),
                producto.getLongitud(), producto.getGrosor(), producto.getUnidadMedida());

        Product guardado = productoRepository.save(producto);
        historial.registrar(guardado, null, "COSTO", costoAntes, guardado.getCostoCompra());
        historial.registrar(guardado, null, "VENTA", precioAntes, guardado.getPrecio());
        stockSync.desdeProducto(guardado);
        return guardado;
    }
}