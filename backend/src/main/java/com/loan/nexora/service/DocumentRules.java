package com.loan.nexora.service;

import java.util.List;
import java.util.Map;
import java.util.Set;

/** Document-type knowledge: required fields, acceptable alternatives, expiry relevance. */
public final class DocumentRules {

    private DocumentRules() {}

    /** Vocabulary Groq may use for detectedType; anything else is treated as UNKNOWN. */
    public static final Set<String> KNOWN_TYPES = Set.of(
            "PAN", "AADHAAR", "DRIVING_LICENSE", "PASSPORT", "VOTER_ID", "ID_PROOF", "ADDRESS_PROOF",
            "UTILITY_BILL", "BANK_STATEMENT", "BUSINESS_REGISTRATION", "ITR", "ADMISSION_LETTER",
            "FEE_STRUCTURE", "ACADEMIC_RECORD", "INCOME_CERTIFICATE", "CASTE_CERTIFICATE", "SALARY_SLIP",
            "OTHER", "UNKNOWN");

    private static final Map<String, List<String>> REQUIRED_FIELDS = Map.ofEntries(
            Map.entry("INCOME_CERTIFICATE", List.of("name", "income", "certificateNumber", "issueDate", "issuingAuthority")),
            Map.entry("CASTE_CERTIFICATE", List.of("name", "category", "certificateNumber", "issuingAuthority", "issueDate")),
            Map.entry("PAN", List.of("name", "panNumber")),
            Map.entry("ID_PROOF", List.of("name", "idNumber")),
            Map.entry("ADDRESS_PROOF", List.of("name", "address")),
            Map.entry("BANK_STATEMENT", List.of("name", "bankName")),
            Map.entry("BUSINESS_REGISTRATION", List.of("businessName", "registrationNumber")),
            Map.entry("ITR", List.of("name", "assessmentYear")),
            Map.entry("ADMISSION_LETTER", List.of("name", "institution")),
            Map.entry("FEE_STRUCTURE", List.of("institution", "totalFee")),
            Map.entry("ACADEMIC_RECORD", List.of("name")));

    /** Detected types that are acceptable for an expected type besides the exact match. */
    private static final Map<String, Set<String>> ACCEPTABLE = Map.of(
            "ID_PROOF", Set.of("AADHAAR", "PASSPORT", "VOTER_ID", "DRIVING_LICENSE", "PAN"),
            "ADDRESS_PROOF", Set.of("AADHAAR", "PASSPORT", "VOTER_ID", "DRIVING_LICENSE", "UTILITY_BILL"));

    /** Fields the AI may return; everything else is dropped (minimises sensitive data kept). */
    public static final Set<String> ALLOWED_FIELDS = Set.of(
            "name", "income", "certificateNumber", "issueDate", "expiryDate", "issuingAuthority", "category",
            "panNumber", "idNumber", "address", "bankName", "businessName", "registrationNumber",
            "assessmentYear", "institution", "totalFee");

    private static final Set<String> HAS_EXPIRY = Set.of("INCOME_CERTIFICATE", "CASTE_CERTIFICATE", "PASSPORT", "DRIVING_LICENSE");

    public static String normalize(String type) {
        return type == null ? "" : type.trim().toUpperCase().replace(' ', '_').replace('-', '_');
    }

    public static List<String> requiredFields(String expectedType) {
        return REQUIRED_FIELDS.getOrDefault(normalize(expectedType), List.of());
    }

    public static boolean isAcceptable(String expectedType, String detectedType) {
        String e = normalize(expectedType), d = normalize(detectedType);
        return e.equals(d) || ACCEPTABLE.getOrDefault(e, Set.of()).contains(d);
    }

    public static boolean mayHaveExpiry(String type) {
        return HAS_EXPIRY.contains(normalize(type));
    }
}
