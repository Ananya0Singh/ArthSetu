package com.loan.nexora.service;

import com.loan.nexora.ai.AiDocumentAnalysis;
import com.loan.nexora.entity.DocumentVerificationStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DocumentVerificationEvaluatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 7);

    private static Map<String, String> goodIncomeData() {
        return Map.of("name", "Ananya Singh", "income", "600000", "certificateNumber", "IC/123",
                "issueDate", "2026-01-10", "issuingAuthority", "Tehsildar", "expiryDate", "2027-01-10");
    }

    private static AiDocumentAnalysis analysis(String type, Map<String, String> data) {
        return new AiDocumentAnalysis(type, true, data, 0.9, List.of(), List.of(), "ok");
    }

    private static DocumentVerificationEvaluator.Result run(String expected, AiDocumentAnalysis a, BigDecimal income) {
        return DocumentVerificationEvaluator.evaluate(new DocumentVerificationEvaluator.Input(
                expected, true, a, "Ananya Singh", income, TODAY));
    }

    @Test
    void correctDocumentTypeIsPreVerified() {
        var r = run("INCOME_CERTIFICATE", analysis("INCOME_CERTIFICATE", goodIncomeData()), new BigDecimal("600000"));
        assertEquals(Boolean.TRUE, r.correctType());
        assertEquals(DocumentVerificationStatus.PRE_VERIFIED, r.status());
        assertEquals(Boolean.FALSE, r.expired());
    }

    @Test
    void wrongDocumentTypeNeedsReupload() {
        var r = run("INCOME_CERTIFICATE", analysis("AADHAAR", Map.of("name", "Ananya Singh")), null);
        assertEquals(Boolean.FALSE, r.correctType());
        assertEquals(DocumentVerificationStatus.NEEDS_REUPLOAD, r.status());
    }

    @Test
    void expiredDocumentIsFlagged() {
        var data = new java.util.HashMap<>(goodIncomeData());
        data.put("expiryDate", "2025-01-01");
        var r = run("INCOME_CERTIFICATE", analysis("INCOME_CERTIFICATE", data), new BigDecimal("600000"));
        assertEquals(Boolean.TRUE, r.expired());
        assertEquals(DocumentVerificationStatus.NEEDS_REUPLOAD, r.status());
    }

    @Test
    void missingRequiredFieldIsAnIssue() {
        var data = new java.util.HashMap<>(goodIncomeData());
        data.remove("certificateNumber");
        var r = run("INCOME_CERTIFICATE", analysis("INCOME_CERTIFICATE", data), new BigDecimal("600000"));
        assertEquals(Boolean.FALSE, r.requiredFieldsPresent());
        assertTrue(r.missingFields().contains("certificateNumber"));
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, r.status());
    }

    @Test
    void nameMismatchNeedsOfficerReview() {
        var data = new java.util.HashMap<>(goodIncomeData());
        data.put("name", "Rahul Kumar");
        var r = run("INCOME_CERTIFICATE", analysis("INCOME_CERTIFICATE", data), new BigDecimal("600000"));
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, r.status());
        assertTrue(r.issues().stream().anyMatch(i -> i.contains("name")));
    }

    @Test
    void incomeMismatchNeedsOfficerReview() {
        var r = run("INCOME_CERTIFICATE", analysis("INCOME_CERTIFICATE", goodIncomeData()), new BigDecimal("300000"));
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, r.status());
        assertTrue(r.issues().stream().anyMatch(i -> i.contains("income")));
    }

    @Test
    void aiFailureGivesReviewRequiredNotRejected() {
        var r = run("INCOME_CERTIFICATE", null, null);
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, r.status());
        assertEquals(DocumentVerificationEvaluator.MANUAL_REVIEW_AI, r.summary());
    }

    @Test
    void ocrFailureGivesReviewRequired() {
        var r = DocumentVerificationEvaluator.evaluate(new DocumentVerificationEvaluator.Input(
                "INCOME_CERTIFICATE", false, null, "Ananya Singh", null, TODAY));
        assertEquals(DocumentVerificationStatus.REVIEW_REQUIRED, r.status());
    }

    @Test
    void aiNeverProducesRejected() {
        var r = run("INCOME_CERTIFICATE", analysis("AADHAAR", Map.of()), null);
        assertNotEquals(DocumentVerificationStatus.REJECTED, r.status());
    }

    @Test
    void idProofAcceptsAadhaar() {
        var r = run("ID_PROOF", analysis("AADHAAR", Map.of("name", "Ananya Singh", "idNumber", "123456789012")), null);
        assertEquals(Boolean.TRUE, r.correctType());
    }
}
