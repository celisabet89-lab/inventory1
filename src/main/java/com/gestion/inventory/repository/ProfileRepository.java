package com.gestion.inventory.repository;

import com.gestion.inventory.domain.Profile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, Long> {
    boolean existsByCi(Long ci);
    boolean existsByCiAndIdProfileNot(Long ci, Long idProfile);
}
