package com.loan.nexora.service;

import com.loan.nexora.entity.RequiredDocument;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RequiredDocumentResolverTest {

    private final RequiredDocument sc = RequiredDocument.builder().documentName("CASTE_CERTIFICATE")
            .requiredWhenAnswerKey("scStatus").requiredWhenAnswerValue("true").build();

    @Test
    void scCertificateRequiredOnlyWhenScStatusTrue() {
        assertTrue(RequiredDocumentResolver.isApplicable(sc, Map.of("scStatus", "true")));
        assertFalse(RequiredDocumentResolver.isApplicable(sc, Map.of("scStatus", "false")));
        assertFalse(RequiredDocumentResolver.isApplicable(sc, Map.of()));
    }

    @Test
    void unconditionalDocumentAlwaysApplies() {
        assertTrue(RequiredDocumentResolver.isApplicable(RequiredDocument.builder().documentName("PAN").build(), Map.of()));
    }
}
