package com.loan.nexora.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GroqDocumentAnalysisParseTest {

    @Test
    void sanitisesUntrustedAiOutput() throws Exception {
        var json = new ObjectMapper().readTree("""
                {"documentTypeDetected":"made up type","isReadable":true,"confidence":7,
                 "extractedData":{"name":"Ananya","evil":"drop me","income":null},"issues":["x"],"warnings":[]}""");
        var a = GroqDocumentAnalysisService.parse(json).orElseThrow();
        assertEquals("UNKNOWN", a.documentTypeDetected());
        assertEquals(1.0, a.confidence());
        assertEquals(1, a.extractedData().size());
        assertTrue(a.extractedData().containsKey("name"));
    }

    @Test
    void nonObjectIsRejected() throws Exception {
        assertTrue(GroqDocumentAnalysisService.parse(new ObjectMapper().readTree("[1,2]")).isEmpty());
    }
}
