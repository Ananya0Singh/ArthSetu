package com.loan.nexora.repository;

import com.loan.nexora.entity.Institution;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InstitutionRepository extends JpaRepository<Institution, Long> {
    java.util.List<Institution> findByActiveTrue();
    long countByActiveTrue();
}
