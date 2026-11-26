package com.loan.nexora.repository;

import com.loan.nexora.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RepaymentRepository extends JpaRepository<Repayment, Long> {
    long countByLoanAccount(com.loan.nexora.entity.LoanAccount loanAccount);
    List<Repayment> findByLoanAccountOrderByPaymentDateDescIdDesc(LoanAccount account);
}
