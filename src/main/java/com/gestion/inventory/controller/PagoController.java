package com.gestion.inventory.controller;

import com.gestion.inventory.domain.Pago;
import com.gestion.inventory.domain.dtorecust.PagoRequest;
import com.gestion.inventory.sevice.IPagoService;
import com.gestion.inventory.useCase.pago.CreatePago;
import com.gestion.inventory.useCase.pago.GetAllPagos;
import com.gestion.inventory.useCase.pago.GetPago;
import com.gestion.inventory.useCase.pago.GetPagosByCodigoCompra;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pagos")
@CrossOrigin(origins = "*")
public class PagoController {

    @Autowired
    CreatePago createPago;
    @Autowired
    GetAllPagos getAllPagos;
    @Autowired
    GetPago getPago;
    @Autowired
    GetPagosByCodigoCompra getPagosByCodigoCompra;
    @Autowired
    IPagoService pagoService;

    public PagoController(
            CreatePago createPago,
            GetAllPagos getAllPagos,
            GetPago getPago,
            GetPagosByCodigoCompra getPagosByCodigoCompra,
            IPagoService pagoService) {
        this.createPago = createPago;
        this.getAllPagos = getAllPagos;
        this.getPago = getPago;
        this.getPagosByCodigoCompra = getPagosByCodigoCompra;
        this.pagoService = pagoService;
    }

    @GetMapping
    public ResponseEntity<List<Pago>> getAll() {
        return ResponseEntity.ok(getAllPagos.execute());
    }
    @GetMapping("/{id}")
    public ResponseEntity<?> getById(@PathVariable Long id) {
        try {
            return ResponseEntity.ok(getPago.execute(id));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(e.getMessage());
        }
    }
    @GetMapping("/compra/{codigoCompra}")
    public ResponseEntity<List<Pago>> getByCodigoCompra(
            @PathVariable String codigoCompra) {

        return ResponseEntity.ok(
                getPagosByCodigoCompra.execute(codigoCompra));
    }
    @PostMapping
    public ResponseEntity<?> create(@RequestBody PagoRequest request) {
        try {
            Pago pago = createPago.execute(request);

            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(pago);

        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(e.getMessage());
        }
    }
    @GetMapping("/{id}/comprobante")
    public ResponseEntity<?> comprobante(@PathVariable Long id) {
        try {
            Pago pago = getPago.execute(id);
            if (!pago.tieneComprobante()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Este pago no tiene comprobante");
            }
            return ResponseEntity.ok(Map.of(
                    "nombre", pago.getComprobanteNombre() == null ? "comprobante" : pago.getComprobanteNombre(),
                    "datos", pago.getComprobante()));
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(e.getMessage());
        }
    }
    @PatchMapping("/{id}/anular")
    public ResponseEntity<?> anular(
            @PathVariable Long id,
            @RequestBody(required = false) Map<String, String> body) {

        try {
            String motivo = body == null
                    ? null
                    : body.get("motivo");

            Pago pago = pagoService.anularPago(id, motivo);

            return ResponseEntity.ok(pago);

        } catch (RuntimeException e) {
            return ResponseEntity.badRequest()
                    .body(e.getMessage());
        }
    }
}