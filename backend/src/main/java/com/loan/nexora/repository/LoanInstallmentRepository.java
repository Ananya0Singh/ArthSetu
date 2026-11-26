package com.loan.nexora.repository;

import com.loan.nexora.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, Long> {
    List<LoanInstallment> findByLoanAccountOrderByInstallmentNumberAsc(LoanAccount account);
}
