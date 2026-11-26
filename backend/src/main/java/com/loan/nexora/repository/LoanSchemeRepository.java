
package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.entity.SchemeType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanSchemeRepository extends JpaRepository<LoanScheme, Long> {

    // Fetch all active schemes
    List<LoanScheme> findByActiveTrue();

    // Count active schemes
    long countByActiveTrue();

    // Find scheme using its unique code
    Optional<LoanScheme> findBySchemeCode(String schemeCode);

    // Fetch active schemes by category
    List<LoanScheme> findBySchemeTypeAndActiveTrue(SchemeType schemeType);

    // Fetch all schemes belonging to a particular category
    List<LoanScheme> findBySchemeType(SchemeType schemeType);

    // Check whether a scheme code already exists
    boolean existsBySchemeCode(String schemeCode);
}
