package com.gestion.inventory.useCase.movements;

import com.gestion.inventory.domain.Existing;
import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.Pago;
import com.gestion.inventory.repository.PagoRepository;
import java.time.LocalDateTime;
import com.gestion.inventory.domain.Product;
import com.gestion.inventory.repository.ExistingRepository;
import com.gestion.inventory.sevice.IMovementsService;
import com.gestion.inventory.sevice.IProductService;
import org.springframework.beans.factory.annotation.Autowired;
import com.gestion.inventory.sevice.StockSyncService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AnularMovements {
    @Autowired
    StockSyncService stockSync;
    @Autowired
    IMovementsService movementsService;
    @Autowired
    ExistingRepository existingRepository;
    @Autowired
    IProductService productService;
    @Autowired
    PagoRepository pagoRepository;
    @Transactional
    public Movements execute(Long id) {
        Movements movimiento =
                movementsService.getById(id);
        if (movimiento == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Movimiento no encontrado: " + id);
        }
        if (
                movimiento.getEstadoMovimiento() != null &&
                        movimiento
                                .getEstadoMovimiento()
                                .equalsIgnoreCase("ANULADO")
        ) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El movimiento ya está anulado");
        }
        Product producto =
                movimiento.getProduct();
        if (producto == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "El movimiento no tiene producto asociado");
        }
        int cantidad =
                movimiento.getCantidad() != null
                        ? movimiento.getCantidad()
                        : 0;
        if (cantidad <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La cantidad del movimiento no es válida");
        }
        Existing stock =
                existingRepository
                        .findByProduct(producto)
                        .orElse(null);
        if (stock == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "No existe stock asociado al producto");
        }
        int stockActual =
                stock.getStockACtual() != null
                        ? stock.getStockACtual()
                        : 0;
        String tipo =
                movimiento.getTipo() != null
                        ? movimiento
                        .getTipo()
                        .trim()
                        .toUpperCase()
                        : "";
        int nuevoStock;
        if (tipo.equals("ENTRADA")
                && (movimiento.getEstadoRegistro() != null
                || com.gestion.inventory.sevice.OnuStockService.esProductoOnu(producto))) {
            // Compra de ONUs: su stock lo dan las ONUs registradas, no la compra.
            nuevoStock = stockActual;
        } else if (tipo.equals("ENTRADA")) {
            nuevoStock =
                    stockActual - cantidad;
            if (nuevoStock < 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "No se puede anular la compra porque el stock actual es insuficiente");
            }
        } else if (tipo.equals("SALIDA")) {
            nuevoStock =
                    stockActual + cantidad;
        } else {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Tipo de movimiento inválido: " + tipo);
        }
        stock.setStockACtual(nuevoStock);
        existingRepository.save(stock);
        stockSync.resolverAlertas(stock);
        producto.setUnidad(nuevoStock);
        productService.save(producto);
        movimiento.setEstadoMovimiento("ANULADO");
        Movements guardado = movementsService.save(movimiento);
        if (tipo.equals("ENTRADA")) {
            anularPagosSiCompraCompletaAnulada(movimiento);
        }
        return guardado;
    }

    /**
     * Si ya no queda ninguna línea activa de la compra, sus pagos activos se anulan
     * para que no cuenten como dinero pagado por una compra que no existe.
     */
    private void anularPagosSiCompraCompletaAnulada(Movements anulado) {
        String codigo = anulado.getCodigo() == null ? "" : anulado.getCodigo().trim();
        if (codigo.isEmpty()) {
            return;
        }
        boolean quedanActivas = movementsService.getAll().stream()
                .filter(m -> m.getCodigo() != null && m.getCodigo().trim().equalsIgnoreCase(codigo))
                .filter(m -> m.getTipo() != null && m.getTipo().trim().equalsIgnoreCase("ENTRADA"))
                .anyMatch(m -> m.getEstadoMovimiento() == null
                        || m.getEstadoMovimiento().trim().isEmpty()
                        || m.getEstadoMovimiento().equalsIgnoreCase("ACTIVO"));
        if (quedanActivas) {
            return;
        }
        for (Pago pago : pagoRepository.findByCodigoCompraOrderByFechaDesc(codigo)) {
            boolean activo = pago.getEstado() == null
                    || pago.getEstado().trim().isEmpty()
                    || "ACTIVO".equalsIgnoreCase(pago.getEstado().trim());
            if (activo) {
                pago.setEstado("ANULADO");
                pago.setMotivoAnulacion("Compra anulada");
                pago.setFechaAnulacion(LocalDateTime.now());
                pagoRepository.save(pago);
            }
        }
    }
}
