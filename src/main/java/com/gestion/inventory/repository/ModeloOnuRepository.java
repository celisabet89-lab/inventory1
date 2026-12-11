package com.gestion.inventory.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import com.gestion.inventory.domain.ModeloOnu;

public interface ModeloOnuRepository extends JpaRepository<ModeloOnu, Long> {
    List<ModeloOnu> findByMarcaId(Long marcaId);
    Optional<ModeloOnu> findFirstByMarcaIdAndNombreIgnoreCase(Long marcaId, String nombre);
}
