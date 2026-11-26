package com.loan.nexora.service;

import com.loan.nexora.ai.GroqDocumentAnalysisService;
import com.loan.nexora.dto.OfficerDocumentDecisionRequest;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.ocr.DocumentTextExtractionService;
import com.loan.nexora.repository.*;
import com.loan.nexora.security.AuthenticatedUserProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DocumentVerificationServiceTest {

    LoanApplicationService loanApplicationService = mock(LoanApplicationService.class);
    LoanApplicationRepository loanApplicationRepository = mock(LoanApplicationRepository.class);
    DocumentRepository documentRepository = mock(DocumentRepository.class);
    DocumentVerificationRepository verificationRepository = mock(DocumentVerificationRepository.class);
    QuestionnaireAnswerRepository answerRepository = mock(QuestionnaireAnswerRepository.class);
    DocumentTextExtractionService extraction = mock(DocumentTextExtractionService.class);
    GroqDocumentAnalysisService groq = mock(GroqDocumentAnalysisService.class);
    ApplicationHistoryService history = mock(ApplicationHistoryService.class);
    AuthenticatedUserProvider userProvider = mock(AuthenticatedUserProvider.class);
    OfficerAccessService officerAccess = mock(OfficerAccessService.class);

    DocumentVerificationService service;
    LoanApplicationEntity app;
    Document doc;

    @BeforeEach
    void setUp() {
        service = new DocumentVerificationService(loanApplicationService, loanApplicationRepository,
                documentRepository, verificationRepository, answerRepository, extraction, groq, history, userProvider, mock(NotificationService.class), officerAccess);
        User customer = User.builder().id(1L).fullName("Ananya Singh").build();
        app = LoanApplicationEntity.builder().id(10L).user(customer).status(ApplicationStatus.UNDER_REVIEW).build();
        RequiredDocument rd = RequiredDocument.builder().id(5L).documentName("INCOME_CERTIFICATE").build();
        doc = Document.builder().id(100L).application(app).documentType(rd).originalFileName("a.pdf")
                .storedFileName("x").filePath("/tmp/none.pdf").contentType("application/pdf").fileSize(10).build();
        when(officerAccess.forAction(10L)).thenReturn(app);
        when(documentRepository.findById(100L)).thenReturn(Optional.of(doc));
        when(documentRepository.findByApplication(app)).thenReturn(List.of(doc));
        when(verificationRepository.findByDocument(doc)).thenReturn(Optional.empty());
        when(verificationRepository.save(any(DocumentVerification.class))).thenAnswer(i -> i.getArgument(0));
        when(answerRepository.findByApplication(app)).thenReturn(List.of());
    }

    @Test
    void groqFailureDoesNotThrowAndNeedsManualReview() {
        when(extraction.extract(any(), any())).thenReturn(
                new DocumentTextExtractionService.ExtractionResult(true, "Income certificate text ......", "PDF_TEXT", null));
        when(groq.analyze(any(), any(), any(), any())).thenThrow(new RuntimeException("groq down"));

        assertDoesNotThrow(() -> service.runSafely(doc));
        DocumentVerification v = service.runVerification(doc);
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, v.getVerificationStatus());
        assertEquals(DocumentVerificationEvaluator.MANUAL_REVIEW_AI, v.getVerificationSummary());
    }

    @Test
    void ocrFailureDoesNotThrowAndNeedsManualReview() {
        when(extraction.extract(any(), any())).thenThrow(new RuntimeException("ocr down"));

        assertDoesNotThrow(() -> service.runSafely(doc));
        DocumentVerification v = service.runVerification(doc);
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, v.getVerificationStatus());
        verifyNoInteractions(groq);
    }

    @Test
    void customerCannotAccessAnotherCustomersDocument() {
        when(loanApplicationService.findOwnedOrThrow(10L)).thenThrow(new ResourceNotFoundException("not found"));
        assertThrows(ResourceNotFoundException.class, () -> service.getVerification(10L, 100L));
        assertThrows(ResourceNotFoundException.class, () -> service.verifyDocument(10L, 100L));
    }

    @Test
    void documentOfAnotherApplicationIsNotFound() {
        LoanApplicationEntity mine = LoanApplicationEntity.builder().id(11L).build();
        when(loanApplicationService.findOwnedOrThrow(11L)).thenReturn(mine);
        assertThrows(ResourceNotFoundException.class, () -> service.getVerification(11L, 100L));
    }

    @Test
    void officerCanVerifyDocumentWithoutChangingApplicationStatus() {
        when(userProvider.getCurrentUser()).thenReturn(User.builder().id(2L).fullName("Officer").build());
        OfficerDocumentDecisionRequest req = new OfficerDocumentDecisionRequest();
        req.setDecision(OfficerDocumentDecision.VERIFIED);

        service.officerDecide(10L, 100L, req);

        assertEquals(DocumentStatus.VERIFIED, doc.getStatus());
        assertEquals(ApplicationStatus.UNDER_REVIEW, app.getStatus());
        verify(history).record(eq(app), eq("DOCUMENT_VERIFIED"), any(), any(), any(), any());
        verify(history, never()).transition(any(), any(), any(), any(), any());
    }

    @Test
    void rejectingDocumentNeedsReasonAndKeepsApplicationStatus() {
        OfficerDocumentDecisionRequest req = new OfficerDocumentDecisionRequest();
        req.setDecision(OfficerDocumentDecision.REJECTED);
        assertThrows(com.loan.nexora.exception.BadRequestException.class, () -> service.officerDecide(10L, 100L, req));
        req.setRemarks("Blurry");
        service.officerDecide(10L, 100L, req);
        assertEquals(DocumentStatus.REJECTED, doc.getStatus());
        assertEquals(ApplicationStatus.UNDER_REVIEW, app.getStatus());
    }
}
