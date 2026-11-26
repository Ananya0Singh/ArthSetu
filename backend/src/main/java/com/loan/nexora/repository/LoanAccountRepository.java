package com.loan.nexora.repository;

import com.loan.nexora.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanAccountRepository extends JpaRepository<LoanAccount, Long> {
    Optional<LoanAccount> findByIdAndUser(Long id, User user);
    Optional<LoanAccount> findByLoanApplication(LoanApplicationEntity application);
    boolean existsByLoanApplication(LoanApplicationEntity application);
    long countByLoanApplication_AssignedOfficer(com.loan.nexora.entity.LoanOfficer officer);
    List<LoanAccount> findByUserOrderByCreatedAtDesc(User user);
    List<LoanAccount> findByLoanStatusIn(java.util.Collection<LoanAccountStatus> statuses);
}
