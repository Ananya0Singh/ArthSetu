package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanAccountEvent;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LoanAccountEventRepository extends JpaRepository<LoanAccountEvent, Long> {
}
