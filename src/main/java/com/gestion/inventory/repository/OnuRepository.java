package com.gestion.inventory.repository;

import java.util.List;

import com.gestion.inventory.domain.Onu;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OnuRepository extends JpaRepository<Onu, Long> {
    boolean existsByMarcaIgnoreCase(String marca);
    List<Onu> findByMarcaIgnoreCase(String marca);
    List<Onu> findBySerialIgnoreCaseOrderByIdDesc(String serial);
}