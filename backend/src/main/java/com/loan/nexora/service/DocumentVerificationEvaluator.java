package com.loan.nexora.service;

import com.loan.nexora.ai.AiDocumentAnalysis;
import com.loan.nexora.entity.DocumentVerificationStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * Pure backend logic that turns (untrusted) AI analysis + application facts into the stored
 * pre-verification result. The AI's own isCorrectDocumentType / requiredFieldsPresent / isExpired
 * claims are NOT used — they are recomputed here. Never yields REJECTED (that is an officer-only,
 * document-level decision) and never touches the loan application.
 */
public final class DocumentVerificationEvaluator {

    private DocumentVerificationEvaluator() {}

    public static final String MANUAL_REVIEW_AI = "AI pre-verification could not be completed. Manual review is required.";
    public static final String MANUAL_REVIEW_OCR = "The document text could not be read automatically. Manual review is required.";

    public record Input(String expectedType, boolean extractionSucceeded, AiDocumentAnalysis analysis,
                        String applicantName, BigDecimal declaredAnnualIncome, LocalDate today) {}

    public record Result(DocumentVerificationStatus status, String detectedType, Boolean readable,
                         Boolean correctType, Boolean requiredFieldsPresent, List<String> missingFields,
                         Map<String, String> extractedData, List<String> issues, List<String> warnings,
                         LocalDate expiryDate, Boolean expired, Double confidence, String summary) {}

    public static Result evaluate(Input in) {
        List<String> issues = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (!in.extractionSucceeded()) {
            warnings.add(MANUAL_REVIEW_OCR);
            return new Result(DocumentVerificationStatus.REVIEW_REQUIRED, null, null, null, null, List.of(),
                    Map.of(), issues, warnings, null, null, null, MANUAL_REVIEW_OCR);
        }
        AiDocumentAnalysis a = in.analysis();
        if (a == null) {
            warnings.add(MANUAL_REVIEW_AI);
            return new Result(DocumentVerificationStatus.REVIEW_REQUIRED, null, null, null, null, List.of(),
                    Map.of(), issues, warnings, null, null, null, MANUAL_REVIEW_AI);
        }

        boolean needsReupload = false;
        boolean needsReview = false;
        String expected = DocumentRules.normalize(in.expectedType());
        String detected = DocumentRules.normalize(a.documentTypeDetected());
        Map<String, String> data = a.extractedData() == null ? Map.of() : a.extractedData();

        // 1. Readability
        Boolean readable = a.readable();
        if (Boolean.FALSE.equals(readable)) {
            issues.add("The document is not clearly readable. Please upload a clearer copy.");
            needsReupload = true;
        }

        // 2. Document type (backend decides)
        Boolean correct = null;
        if (!expected.isEmpty()) {
            if (detected.isEmpty() || detected.equals("UNKNOWN") || detected.equals("OTHER")) {
                warnings.add("The document type could not be determined; an officer will check it.");
                needsReview = true;
            } else {
                correct = DocumentRules.isAcceptable(expected, detected);
                if (!correct) {
                    issues.add("This looks like a " + detected + " but a " + expected + " is required.");
                    needsReupload = true;
                }
            }
        }

        // 3. Required fields (backend decides, based on what was actually extracted)
        List<String> missing = new ArrayList<>();
        for (String f : DocumentRules.requiredFields(expected)) {
            String v = data.get(f);
            if (v == null || v.isBlank()) missing.add(f);
        }
        Boolean fieldsPresent = DocumentRules.requiredFields(expected).isEmpty() ? null : missing.isEmpty();
        if (!missing.isEmpty() && !Boolean.FALSE.equals(correct)) {
            issues.add("Required details not found on the document: " + String.join(", ", missing) + ".");
            needsReview = true;
        }

        // 4. Expiry
        LocalDate expiry = parseDate(data.get("expiryDate"));
        Boolean expired = null;
        if (expiry != null) {
            expired = expiry.isBefore(in.today());
            if (expired) {
                issues.add("The document appears to have expired on " + expiry + ". Please upload a valid one.");
                needsReupload = true;
            }
        } else if (data.get("expiryDate") != null && !data.get("expiryDate").isBlank()) {
            warnings.add("The expiry date could not be understood; an officer will check it.");
        }

        // 5. Consistency with the application (flag only — never auto-reject)
        String docName = data.get("name");
        if (docName != null && !docName.isBlank() && in.applicantName() != null && !namesMatch(in.applicantName(), docName)) {
            issues.add("The name on the document does not match the applicant's name on the application.");
            needsReview = true;
        }
        BigDecimal docIncome = parseAmount(data.get("income"));
        if (docIncome != null && in.declaredAnnualIncome() != null && in.declaredAnnualIncome().signum() > 0) {
            BigDecimal diff = docIncome.subtract(in.declaredAnnualIncome()).abs();
            if (diff.compareTo(in.declaredAnnualIncome().multiply(new BigDecimal("0.10"))) > 0) {
                issues.add("The income on the document differs from the income declared in the application.");
                needsReview = true;
            }
        }

        // 6. Confidence
        double confidence = a.confidence() == null ? 0.0 : a.confidence();
        if (confidence < 0.5) {
            warnings.add("The AI had low confidence in this analysis.");
            needsReview = true;
        }
        if (a.issues() != null) issues.addAll(a.issues());
        if (a.warnings() != null) warnings.addAll(a.warnings());

        DocumentVerificationStatus status = needsReupload ? DocumentVerificationStatus.NEEDS_REUPLOAD
                : needsReview ? DocumentVerificationStatus.REVIEW_REQUIRED
                : DocumentVerificationStatus.PRE_VERIFIED;
        // AI-reported issues alone should still send it to an officer.
        if (status == DocumentVerificationStatus.PRE_VERIFIED && a.issues() != null && !a.issues().isEmpty()) {
            status = DocumentVerificationStatus.REVIEW_REQUIRED;
        }

        String summary = a.summary() != null && !a.summary().isBlank() ? a.summary()
                : status == DocumentVerificationStatus.PRE_VERIFIED
                    ? "Document appears readable and matches the expected document type." : "See issues below.";
        return new Result(status, detected.isEmpty() ? null : detected, readable, correct, fieldsPresent, missing,
                data, issues, warnings, expiry, expired, confidence, summary);
    }

    // ---- helpers ----

    static boolean namesMatch(String a, String b) {
        Set<String> ta = tokens(a), tb = tokens(b);
        if (ta.isEmpty() || tb.isEmpty()) return true; // nothing comparable
        Set<String> small = ta.size() <= tb.size() ? ta : tb;
        Set<String> large = ta.size() <= tb.size() ? tb : ta;
        long common = small.stream().filter(large::contains).count();
        return common >= Math.max(1, (long) Math.ceil(small.size() * 0.5)) && common >= Math.min(2, small.size());
    }

    private static Set<String> tokens(String s) {
        Set<String> out = new LinkedHashSet<>();
        for (String t : s.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\s]", " ").split("\\s+")) {
            if (t.length() > 1 && !Set.of("mr", "mrs", "ms", "shri", "smt", "sri", "kumari", "dr").contains(t)) out.add(t);
        }
        return out;
    }

    static BigDecimal parseAmount(String s) {
        if (s == null || s.isBlank()) return null;
        return com.loan.nexora.ai.AnswerNormalizer.parseAmount(s).orElse(null);
    }

    private static final List<DateTimeFormatter> FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"), DateTimeFormatter.ofPattern("dd.MM.yyyy"));

    static LocalDate parseDate(String s) {
        if (s == null || s.isBlank()) return null;
        for (DateTimeFormatter f : FORMATS) {
            try { return LocalDate.parse(s.trim(), f); } catch (DateTimeParseException ignored) { }
        }
        return null;
    }
}
