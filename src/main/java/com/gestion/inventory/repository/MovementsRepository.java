package com.gestion.inventory.repository;

import com.gestion.inventory.domain.Movements;
import com.gestion.inventory.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;


public interface MovementsRepository extends JpaRepository<Movements, Long> {
    List<Movements> findByProductAndTipoAndEstadoRegistroOrderByFechaAsc(Product product, String tipo, String estadoRegistro);
}
