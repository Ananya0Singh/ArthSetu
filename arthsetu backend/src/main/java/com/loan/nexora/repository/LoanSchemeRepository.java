package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanScheme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanSchemeRepository extends JpaRepository<LoanScheme, Long> {
    List<LoanScheme> findByActiveTrue();
    Optional<LoanScheme> findBySchemeCode(String schemeCode);
}
