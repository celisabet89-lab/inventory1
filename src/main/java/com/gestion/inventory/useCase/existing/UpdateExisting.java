package com.gestion.inventory.useCase.existing;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.gestion.inventory.domain.Existing;
import com.gestion.inventory.domain.dtorecust.ExistingRequest;
import com.gestion.inventory.sevice.IExistingService;
import com.gestion.inventory.sevice.StockSyncService;

@Service
public class UpdateExisting {
    @Autowired
    IExistingService existingService;
    @Autowired
    StockSyncService stockSync;
    @org.springframework.transaction.annotation.Transactional
    public Existing execute(Long id, ExistingRequest existingRequest){
        Existing existingUpdate= existingService.getById(id);
        if (!com.gestion.inventory.sevice.OnuStockService.esProductoOnu(existingUpdate.getProduct()))
            existingUpdate.setStockACtual(existingRequest.getStockACtual());
        existingUpdate.setStockMinimo(existingRequest.getStockMinimo());
        Existing guardado = existingService.save(existingUpdate);
        stockSync.desdeStock(guardado);
        return guardado;
    }
}