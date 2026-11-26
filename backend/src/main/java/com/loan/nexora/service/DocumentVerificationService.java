package com.loan.nexora.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.loan.nexora.ai.AiDocumentAnalysis;
import com.loan.nexora.ai.GroqDocumentAnalysisService;
import com.loan.nexora.dto.DocumentVerificationResponse;
import com.loan.nexora.dto.OfficerDocumentDecisionRequest;
import com.loan.nexora.dto.OfficerDocumentVerificationResponse;
import com.loan.nexora.entity.*;
import com.loan.nexora.exception.BadRequestException;
import com.loan.nexora.exception.ResourceNotFoundException;
import com.loan.nexora.ocr.DocumentTextExtractionService;
import com.loan.nexora.repository.DocumentRepository;
import com.loan.nexora.repository.DocumentVerificationRepository;
import com.loan.nexora.repository.LoanApplicationRepository;
import com.loan.nexora.repository.QuestionnaireAnswerRepository;
import com.loan.nexora.security.AuthenticatedUserProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Phase 8 orchestration: upload -> text extraction -> Groq analysis -> backend evaluation -> stored
 * AI PRE-VERIFICATION. Trust model: AI interprets, the backend validates, the officer decides. Nothing
 * here ever changes a loan application's status. Processing is synchronous but each step is isolated
 * so it can be moved to an async worker later.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentVerificationService {

    private static final int MAX_STORED_TEXT = 20_000;
    private static final String DISCLAIMER =
            "AI PRE-VERIFICATION only — not bank verified. Final document verification rests with the loan officer.";

    private final LoanApplicationService loanApplicationService;
    private final LoanApplicationRepository loanApplicationRepository;
    private final DocumentRepository documentRepository;
    private final DocumentVerificationRepository verificationRepository;
    private final QuestionnaireAnswerRepository questionnaireAnswerRepository;
    private final DocumentTextExtractionService textExtractionService;
    private final GroqDocumentAnalysisService groqDocumentAnalysisService;
    private final ApplicationHistoryService applicationHistoryService;
    private final AuthenticatedUserProvider authenticatedUserProvider;
    private final NotificationService notificationService;
    private final OfficerAccessService officerAccessService;

    private final ObjectMapper mapper = new ObjectMapper();

    // ================= pipeline =================

    /** Called right after upload. NEVER throws: the upload must stay successful whatever happens here. */
    public void runSafely(Document document) {
        try {
            runVerification(document);
        } catch (Throwable t) {
            log.warn("Document pre-verification failed unexpectedly: {}", t.getClass().getSimpleName());
            try {
                DocumentVerification v = verificationRepository.findByDocument(document)
                        .orElseGet(() -> newVerification(document));
                v.setVerificationStatus(DocumentVerificationStatus.REVIEW_REQUIRED);
                v.setVerificationSummary(DocumentVerificationEvaluator.MANUAL_REVIEW_AI);
                verificationRepository.save(v);
            } catch (Throwable ignored) {
                // Even this is best-effort; the document itself is already stored.
            }
        }
    }

    DocumentVerification runVerification(Document document) {
        LoanApplicationEntity application = document.getApplication();
        DocumentVerification v = verificationRepository.findByDocument(document)
                .orElseGet(() -> newVerification(document));
        v.setVerificationStatus(DocumentVerificationStatus.PROCESSING);
        v = verificationRepository.save(v);

        String expected = document.getDocumentType() != null ? document.getDocumentType().getDocumentName() : null;

        DocumentTextExtractionService.ExtractionResult extraction;
        try {
            extraction = textExtractionService.extract(Path.of(document.getFilePath()), document.getContentType());
        } catch (Throwable t) {
            extraction = DocumentTextExtractionService.ExtractionResult.failure("The document could not be read automatically.");
        }
        if (extraction == null) {
            extraction = DocumentTextExtractionService.ExtractionResult.failure("The document could not be read automatically.");
        }

        String applicantName = application.getUser() != null ? application.getUser().getFullName() : null;
        BigDecimal declaredIncome = declaredAnnualIncome(application);
        String redactedText = extraction.success() ? redact(extraction.text()) : "";

        AiDocumentAnalysis analysis = null;
        if (extraction.success()) {
            try {
                analysis = groqDocumentAnalysisService.analyze(expected == null ? "UNKNOWN" : expected,
                        redactedText, applicantName, declaredIncome == null ? null : declaredIncome.toPlainString()).orElse(null);
            } catch (Throwable t) {
                analysis = null; // Groq failure -> manual review, upload unaffected
            }
        }

        DocumentVerificationEvaluator.Result r = DocumentVerificationEvaluator.evaluate(
                new DocumentVerificationEvaluator.Input(expected, extraction.success(), analysis,
                        applicantName, declaredIncome, LocalDate.now()));

        v.setExpectedDocumentType(expected);
        v.setDetectedDocumentType(r.detectedType());
        v.setVerificationStatus(r.status());
        v.setReadable(r.readable());
        v.setCorrectDocumentType(r.correctType());
        v.setRequiredFieldsPresent(r.requiredFieldsPresent());
        v.setExtractionMethod(extraction.method());
        v.setExtractedText(redactedText.length() > MAX_STORED_TEXT ? redactedText.substring(0, MAX_STORED_TEXT) : redactedText);
        v.setExtractedDataJson(toJson(maskSensitive(r.extractedData())));
        v.setMissingFieldsJson(toJson(r.missingFields()));
        v.setIssuesJson(toJson(r.issues()));
        v.setWarningsJson(toJson(r.warnings()));
        v.setExpiryDate(r.expiryDate());
        v.setExpired(r.expired());
        v.setAiConfidence(r.confidence());
        v.setVerificationSummary(r.summary());
        v.setVerifiedAt(LocalDateTime.now());
        return verificationRepository.save(v);
    }

    // ================= customer =================

    @Transactional
    public DocumentVerificationResponse verifyDocument(Long applicationId, Long documentId) {
        Document doc = findOwnedDocument(applicationId, documentId);
        verificationRepository.findByDocument(doc).ifPresent(existing -> {
            if (existing.getOfficerDecision() != null) {
                throw new BadRequestException("This document has already been reviewed by an officer");
            }
        });
        return toCustomerResponse(runVerification(doc), doc);
    }

    @Transactional(readOnly = true)
    public DocumentVerificationResponse getVerification(Long applicationId, Long documentId) {
        Document doc = findOwnedDocument(applicationId, documentId);
        DocumentVerification v = verificationRepository.findByDocument(doc)
                .orElseThrow(() -> new ResourceNotFoundException("No verification found for this document yet"));
        return toCustomerResponse(v, doc);
    }

    @Transactional(readOnly = true)
    public List<DocumentVerificationResponse> listVerifications(Long applicationId) {
        LoanApplicationEntity app = loanApplicationService.findOwnedOrThrow(applicationId);
        List<Document> docs = documentRepository.findByApplication(app);
        return verificationRepository.findByDocumentIn(docs).stream()
                .map(v -> toCustomerResponse(v, v.getDocument())).toList();
    }

    // ================= officer =================

    @Transactional(readOnly = true)
    public OfficerDocumentVerificationResponse getForOfficer(Long applicationId, Long documentId) {
        officerAccessService.forView(applicationId);
        Document doc = findDocumentOfApplication(applicationId, documentId);
        DocumentVerification v = verificationRepository.findByDocument(doc)
                .orElseThrow(() -> new ResourceNotFoundException("No verification found for this document yet"));
        return toOfficerResponse(v, doc);
    }

    @Transactional(readOnly = true)
    public List<OfficerDocumentVerificationResponse> listForOfficer(Long applicationId) {
        LoanApplicationEntity app = officerAccessService.forView(applicationId);
        List<Document> docs = documentRepository.findByApplication(app);
        return verificationRepository.findByDocumentIn(docs).stream()
                .map(v -> toOfficerResponse(v, v.getDocument())).toList();
    }

    /** Final, human, DOCUMENT-level decision. Does not change the loan application's status. */
    @Transactional
    public OfficerDocumentVerificationResponse officerDecide(Long applicationId, Long documentId,
                                                             OfficerDocumentDecisionRequest request) {
        LoanApplicationEntity app = officerAccessService.forAction(applicationId); // must be assigned to this officer (or admin)
        Document doc = findDocumentOfApplication(applicationId, documentId);
        if (app.getStatus() != ApplicationStatus.UNDER_REVIEW && app.getStatus() != ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED) {
            throw new BadRequestException("Documents can be verified only while the application is under review");
        }
        OfficerDocumentDecision decision = request.getDecision();
        String remarks = request.getRemarks() == null ? null : request.getRemarks().trim();
        if (decision != OfficerDocumentDecision.VERIFIED && (remarks == null || remarks.isBlank())) {
            throw new BadRequestException("Please give a reason when rejecting a document or requesting a re-upload");
        }

        User officer = authenticatedUserProvider.getCurrentUser();
        DocumentVerification v = verificationRepository.findByDocument(doc).orElseGet(() -> {
            DocumentVerification nv = newVerification(doc);
            nv.setVerificationStatus(DocumentVerificationStatus.REVIEW_REQUIRED);
            return nv;
        });
        v.setOfficerDecision(decision);
        v.setOfficerRemarks(remarks);
        v.setOfficerReviewedBy(officer);
        v.setOfficerReviewedAt(LocalDateTime.now());

        switch (decision) {
            case VERIFIED -> doc.setStatus(DocumentStatus.VERIFIED);
            case REJECTED -> {
                doc.setStatus(DocumentStatus.REJECTED);
                v.setVerificationStatus(DocumentVerificationStatus.REJECTED);
            }
            case REQUEST_REUPLOAD -> {
                doc.setStatus(DocumentStatus.REUPLOAD_REQUESTED);
                v.setVerificationStatus(DocumentVerificationStatus.NEEDS_REUPLOAD);
            }
        }
        documentRepository.save(doc);
        v = verificationRepository.save(v);

        applicationHistoryService.record(app, "DOCUMENT_" + decision.name(), app.getStatus(), app.getStatus(),
                "Document " + (doc.getDocumentType() != null ? doc.getDocumentType().getDocumentName() : doc.getOriginalFileName())
                        + ": " + decision + (remarks != null ? " — " + remarks : ""), officer);
        // A rejected / re-upload-requested document reopens the application for the customer so a replacement can be
        // uploaded; it is never approved or rejected here.
        if (decision != OfficerDocumentDecision.VERIFIED && app.getStatus() == ApplicationStatus.UNDER_REVIEW) {
            applicationHistoryService.transition(app, ApplicationStatus.ADDITIONAL_INFORMATION_REQUIRED,
                    "ADDITIONAL_INFORMATION_REQUESTED", "Replacement document needed: " + remarks, officer);
            loanApplicationRepository.save(app);
        }
        notificationService.notify(app.getUser(), NotificationType.DOCUMENT_UPDATE, "Document update",
                "An officer reviewed your document " + (doc.getDocumentType() != null ? doc.getDocumentType().getDocumentName() : doc.getOriginalFileName())
                        + ": " + decision.name().replace('_', ' ').toLowerCase() + ".");
        return toOfficerResponse(v, doc);
    }

    // ================= helpers =================

    private Document findOwnedDocument(Long applicationId, Long documentId) {
        LoanApplicationEntity app = loanApplicationService.findOwnedOrThrow(applicationId); // ownership
        return matchDocument(app.getId(), documentId);
    }

    private Document findDocumentOfApplication(Long applicationId, Long documentId) {
        return matchDocument(applicationId, documentId);
    }

    private Document matchDocument(Long applicationId, Long documentId) {
        Document doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Document not found: " + documentId));
        if (!doc.getApplication().getId().equals(applicationId)) {
            throw new ResourceNotFoundException("Document not found: " + documentId);
        }
        return doc;
    }

    private DocumentVerification newVerification(Document document) {
        return DocumentVerification.builder().document(document)
                .verificationStatus(DocumentVerificationStatus.PENDING).build();
    }

    private BigDecimal declaredAnnualIncome(LoanApplicationEntity application) {
        try {
            return questionnaireAnswerRepository.findByApplication(application).stream()
                    .filter(a -> "annualFamilyIncome".equals(a.getQuestionDefinition().getQuestionKey()))
                    .map(QuestionnaireAnswer::getAnswerValue)
                    .filter(Objects::nonNull)
                    .findFirst().map(s -> new BigDecimal(s.trim())).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    /** Masks Aadhaar-style 12-digit numbers so full identifiers are neither sent to Groq nor stored. */
    static String redact(String text) {
        if (text == null) return "";
        return text.replaceAll("\\b(\\d{4})[ -]?(\\d{4})[ -]?(\\d{4})\\b", "XXXX XXXX $3")
                .replaceAll("\\b([A-Za-z])[A-Za-z]{4}\\d{4}([A-Za-z])\\b", "$1XXXX0000$2") // PAN, shape kept
                .replaceAll("\\b\\d{9,18}\\b", "XXXXXXXX");                                   // bank account-like numbers
    }

    static Map<String, String> maskSensitive(Map<String, String> data) {
        Map<String, String> out = new LinkedHashMap<>(data == null ? Map.of() : data);
        for (String k : List.of("idNumber", "panNumber", "aadhaarNumber", "accountNumber", "bankAccountNumber")) {
            String v = out.get(k);
            if (v != null && v.length() > 4) {
                out.put(k, "X".repeat(v.length() - 4) + v.substring(v.length() - 4));
            }
        }
        return out;
    }

    private String toJson(Object o) {
        try { return mapper.writeValueAsString(o); } catch (Exception e) { return null; }
    }

    private List<String> listFrom(String json) {
        if (json == null) return List.of();
        try { return mapper.readValue(json, new TypeReference<List<String>>() {}); } catch (Exception e) { return List.of(); }
    }

    private Map<String, String> mapFrom(String json) {
        if (json == null) return Map.of();
        try { return mapper.readValue(json, new TypeReference<Map<String, String>>() {}); } catch (Exception e) { return Map.of(); }
    }

    DocumentVerificationResponse toCustomerResponse(DocumentVerification v, Document doc) {
        boolean reupload = v.getVerificationStatus() == DocumentVerificationStatus.NEEDS_REUPLOAD
                || v.getOfficerDecision() == OfficerDocumentDecision.REJECTED
                || v.getOfficerDecision() == OfficerDocumentDecision.REQUEST_REUPLOAD;
        return DocumentVerificationResponse.builder()
                .documentId(doc.getId())
                .originalFileName(doc.getOriginalFileName())
                .expectedDocumentType(v.getExpectedDocumentType())
                .detectedDocumentType(v.getDetectedDocumentType())
                .verificationStatus(v.getVerificationStatus())
                .readable(v.getReadable())
                .correctDocumentType(v.getCorrectDocumentType())
                .requiredFieldsPresent(v.getRequiredFieldsPresent())
                .missingFields(listFrom(v.getMissingFieldsJson()))
                .issues(listFrom(v.getIssuesJson()))
                .warnings(listFrom(v.getWarningsJson()))
                .expiryDate(v.getExpiryDate())
                .expired(v.getExpired())
                .reuploadRequired(reupload)
                .aiSummary(v.getVerificationSummary())
                .officerDecision(v.getOfficerDecision())
                .officerRemarks(v.getOfficerRemarks())
                .verifiedAt(v.getVerifiedAt())
                .build();
    }

    private OfficerDocumentVerificationResponse toOfficerResponse(DocumentVerification v, Document doc) {
        return OfficerDocumentVerificationResponse.builder()
                .verification(toCustomerResponse(v, doc))
                .contentType(doc.getContentType())
                .extractionMethod(v.getExtractionMethod())
                .aiConfidence(v.getAiConfidence())
                .extractedData(mapFrom(v.getExtractedDataJson()))
                .extractedText(v.getExtractedText())
                .disclaimer(DISCLAIMER)
                .build();
    }
}
