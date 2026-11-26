package com.loan.nexora.repository;

import com.loan.nexora.entity.ApplicationHistory;
import com.loan.nexora.entity.LoanApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Scaffolding for Phase 2 — no service currently writes to or reads
 * from this repository.
 */
public interface ApplicationHistoryRepository extends JpaRepository<ApplicationHistory, Long> {
    List<ApplicationHistory> findByApplicationOrderByCreatedAtAsc(LoanApplicationEntity application);
    boolean existsByApplicationAndEventType(LoanApplicationEntity application, String eventType);
    List<ApplicationHistory> findTop50ByOrderByCreatedAtDesc();
}
