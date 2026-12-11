package com.gestion.inventory.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.gestion.inventory.domain.AuditoriaRegistro;
public interface AuditoriaRepository extends JpaRepository<AuditoriaRegistro, Long> {
    Optional<AuditoriaRegistro> findTopByOrderByIdDesc();
    Page<AuditoriaRegistro> findAllByOrderByIdDesc(Pageable pageable);

    @Query(value = "select a from AuditoriaRegistro a "
            + "where lower(a.usuario) like lower(concat('%', :usuario, '%')) "
            + "and a.fecha >= :desde and a.fecha <= :hasta order by a.id desc",
            countQuery = "select count(a) from AuditoriaRegistro a "
                    + "where lower(a.usuario) like lower(concat('%', :usuario, '%')) "
                    + "and a.fecha >= :desde and a.fecha <= :hasta")
    Page<AuditoriaRegistro> buscar(@Param("usuario") String usuario,
                                   @Param("desde") LocalDateTime desde,
                                   @Param("hasta") LocalDateTime hasta,
                                   Pageable pageable);
}
