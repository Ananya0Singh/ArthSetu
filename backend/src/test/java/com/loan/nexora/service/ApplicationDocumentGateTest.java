package com.loan.nexora.service;

import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.repository.DocumentRepository;
import com.loan.nexora.repository.DocumentVerificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApplicationDocumentGateTest {

    DocumentRepository docs = mock(DocumentRepository.class);
    DocumentVerificationRepository verifications = mock(DocumentVerificationRepository.class);
    RequiredDocumentResolver resolver = mock(RequiredDocumentResolver.class);
    ApplicationDocumentGate gate = new ApplicationDocumentGate(docs, verifications, resolver);

    LoanApplicationEntity app = LoanApplicationEntity.builder().id(1L).build();
    RequiredDocument pan = RequiredDocument.builder().id(10L).documentName("PAN").mandatory(true).build();

    @BeforeEach
    void setUp() {
        when(resolver.resolve(app)).thenReturn(List.of(pan));
    }

    private Document doc(long id, DocumentStatus status) {
        return Document.builder().id(id).application(app).documentType(pan).status(status).build();
    }

    private void verification(Document d, OfficerDocumentDecision decision, DocumentVerificationStatus ai) {
        when(verifications.findByDocument(d)).thenReturn(Optional.of(DocumentVerification.builder().document(d)
                .verificationStatus(ai).officerDecision(decision).build()));
    }

    @Test
    void aiPreVerifiedIsNotOfficerVerified() {
        Document d = doc(1, DocumentStatus.UPLOADED);
        when(docs.findByApplication(app)).thenReturn(List.of(d));
        verification(d, null, DocumentVerificationStatus.PRE_VERIFIED);
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryOfficerVerified(app));
    }

    @Test
    void officerVerifiedCurrentDocumentPasses() {
        Document d = doc(1, DocumentStatus.VERIFIED);
        when(docs.findByApplication(app)).thenReturn(List.of(d));
        verification(d, OfficerDocumentDecision.VERIFIED, DocumentVerificationStatus.PRE_VERIFIED);
        assertDoesNotThrow(() -> gate.requireMandatoryOfficerVerified(app));
    }

    @Test
    void rejectedDocumentCannotSatisfyRequirement() {
        Document d = doc(1, DocumentStatus.REJECTED);
        when(docs.findByApplication(app)).thenReturn(List.of(d));
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryUploaded(app));
        verification(d, OfficerDocumentDecision.REJECTED, DocumentVerificationStatus.REJECTED);
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryOfficerVerified(app));
    }

    @Test
    void replacementBecomesTheCurrentDocumentAndOldOneStaysInHistory() {
        Document old = doc(1, DocumentStatus.REJECTED);
        Document replacement = doc(2, DocumentStatus.UPLOADED);
        when(docs.findByApplication(app)).thenReturn(List.of(old, replacement));
        assertEquals(2L, gate.currentDocuments(app).get(10L).getId());
        assertDoesNotThrow(() -> gate.requireMandatoryUploaded(app));
        // an old VERIFIED file must not satisfy approval once a newer unverified upload exists
        Document oldVerified = doc(1, DocumentStatus.VERIFIED);
        when(docs.findByApplication(app)).thenReturn(List.of(oldVerified, replacement));
        verification(oldVerified, OfficerDocumentDecision.VERIFIED, DocumentVerificationStatus.PRE_VERIFIED);
        verification(replacement, null, DocumentVerificationStatus.REVIEW_REQUIRED);
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryOfficerVerified(app));
    }

    @Test
    void missingMandatoryDocumentBlocksSubmissionAndApproval() {
        when(docs.findByApplication(app)).thenReturn(List.of());
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryUploaded(app));
        assertThrows(BadRequestException.class, () -> gate.requireMandatoryOfficerVerified(app));
    }
}
