package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanApplicationEntity;
import com.loan.nexora.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LoanApplicationRepository extends JpaRepository<LoanApplicationEntity, Long> {
    List<LoanApplicationEntity> findByUserOrderByCreatedAtDesc(User user);
    Optional<LoanApplicationEntity> findByIdAndUser(Long id, User user);
}
