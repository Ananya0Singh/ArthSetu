package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.LoanCalculation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface LoanCalculationRepository extends JpaRepository<LoanCalculation, Long> {
    Optional<LoanCalculation> findFirstByApplicationOrderByIdDesc(LoanApplicationEntity application);
}
