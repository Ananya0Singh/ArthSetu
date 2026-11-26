package com.loan.nexora.repository;

import com.loan.nexora.entity.Document;
import com.loan.nexora.entity.DocumentVerification;
import com.loan.nexora.entity.DocumentVerificationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DocumentVerificationRepository extends JpaRepository<DocumentVerification, Long> {
    Optional<DocumentVerification> findByDocument(Document document);

    /** Documents still awaiting an officer decision (no officer decision recorded yet, AI not blocked on upload). */
    long countByOfficerDecisionIsNullAndVerificationStatusIn(java.util.Collection<DocumentVerificationStatus> statuses);

    @org.springframework.data.jpa.repository.Query("select count(v) from DocumentVerification v where v.officerDecision is null "
            + "and v.verificationStatus in :statuses and v.document.application.assignedOfficer.id = :officerId")
    long countPendingForOfficer(@org.springframework.data.repository.query.Param("officerId") Long officerId,
                                @org.springframework.data.repository.query.Param("statuses") java.util.Collection<DocumentVerificationStatus> statuses);
    List<DocumentVerification> findByDocumentIn(Collection<Document> documents);
}
