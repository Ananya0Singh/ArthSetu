package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.DocumentRepository;
import com.loan.nexora.repository.DocumentVerificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Single place that answers "which upload currently satisfies a required-document slot" and whether
 * the mandatory documents are good enough to submit / approve. Older uploads stay in history but never
 * satisfy a slot once a newer upload exists. AI PRE_VERIFIED never equals officer VERIFIED.
 */
@Component
@RequiredArgsConstructor
public class ApplicationDocumentGate {

    private final DocumentRepository documentRepository;
    private final DocumentVerificationRepository verificationRepository;
    private final RequiredDocumentResolver requiredDocumentResolver;

    /** Latest upload per required-document slot (highest id wins). */
    public Map<Long, Document> currentDocuments(LoanApplicationEntity application) {
        Map<Long, Document> current = new HashMap<>();
        for (Document d : documentRepository.findByApplication(application)) {
            if (d.getDocumentType() == null) continue;
            current.merge(d.getDocumentType().getId(), d, (a, b) -> a.getId() > b.getId() ? a : b);
        }
        return current;
    }

    /** A current upload that the officer has not rejected / sent back. */
    public static boolean isUsable(Document d) {
        return d != null && d.getStatus() != DocumentStatus.REJECTED && d.getStatus() != DocumentStatus.REUPLOAD_REQUESTED;
    }

    /** Submission: every applicable mandatory slot has a usable current upload. */
    public void requireMandatoryUploaded(LoanApplicationEntity application) {
        Map<Long, Document> current = currentDocuments(application);
        boolean missing = requiredDocumentResolver.resolve(application).stream()
                .filter(RequiredDocument::isMandatory)
                .anyMatch(rd -> !isUsable(current.get(rd.getId())));
        if (missing) throw new BadRequestException("Please upload all mandatory documents before submitting your application");
    }

    /** Approval: every applicable mandatory slot's CURRENT upload must be officially verified by an officer. */
    public void requireMandatoryOfficerVerified(LoanApplicationEntity application) {
        Map<Long, Document> current = currentDocuments(application);
        List<String> problems = new ArrayList<>();
        for (RequiredDocument rd : requiredDocumentResolver.resolve(application)) {
            if (!rd.isMandatory()) continue;
            Document d = current.get(rd.getId());
            if (d == null) { problems.add(rd.getDocumentName() + " (missing)"); continue; }
            Optional<DocumentVerification> v = verificationRepository.findByDocument(d);
            boolean officerVerified = d.getStatus() == DocumentStatus.VERIFIED
                    && v.isPresent() && v.get().getOfficerDecision() == OfficerDocumentDecision.VERIFIED;
            if (!officerVerified) problems.add(rd.getDocumentName() + " (not verified by an officer)");
        }
        if (!problems.isEmpty()) {
            throw new BadRequestException("Cannot approve: mandatory documents not verified - " + String.join(", ", problems));
        }
    }
}
