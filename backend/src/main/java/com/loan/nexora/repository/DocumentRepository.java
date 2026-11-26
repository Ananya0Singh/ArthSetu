package com.loan.nexora.repository;

import com.loan.nexora.entity.Document;
import com.loan.nexora.entity.LoanApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DocumentRepository extends JpaRepository<Document, Long> {
    List<Document> findByApplication(LoanApplicationEntity application);
}
