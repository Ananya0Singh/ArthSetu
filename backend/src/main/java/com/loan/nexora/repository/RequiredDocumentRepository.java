package com.loan.nexora.repository;

import com.loan.nexora.entity.LoanScheme;
import com.loan.nexora.entity.RequiredDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RequiredDocumentRepository extends JpaRepository<RequiredDocument, Long> {
    List<RequiredDocument> findByLoanScheme(LoanScheme loanScheme);
}
