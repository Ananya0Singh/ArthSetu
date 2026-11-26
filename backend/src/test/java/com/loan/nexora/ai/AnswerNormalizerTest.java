package com.loan.nexora.ai;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class AnswerNormalizerTest {

    @Test
    void parsesIndianAmountFormats() {
        for (String s : new String[]{"6 lakh", "6 lakhs", "₹6 lakh", "6L", "6 lakh rupees", "around 6 lakh", "6,00,000", "600000"}) {
            assertEquals(0, new BigDecimal("600000").compareTo(AnswerNormalizer.parseAmount(s).orElseThrow()), s);
        }
        assertEquals(0, new BigDecimal("15000000").compareTo(AnswerNormalizer.parseAmount("1.5 crore").orElseThrow()));
    }

    @Test
    void ambiguousOrMissingAmountIsNotGuessed() {
        assertTrue(AnswerNormalizer.parseAmount("5 lakh or 6 lakh").isEmpty());
        assertTrue(AnswerNormalizer.parseAmount("not sure").isEmpty());
    }

    @Test
    void parsesHinglishBooleans() {
        assertEquals("true", AnswerNormalizer.parseBoolean("Haan").orElseThrow());
        assertEquals("false", AnswerNormalizer.parseBoolean("nahi").orElseThrow());
        assertTrue(AnswerNormalizer.parseBoolean("maybe").isEmpty());
    }

    @Test
    void categoryMapping() {
        assertEquals("EDUCATION", AiApplicationService.toCategory("EDUCATION_LOAN"));
        assertEquals("MICRO_FINANCE", AiApplicationService.toCategory("MICRO_FINANCE_LOAN"));
        assertEquals("TERM_LOAN", AiApplicationService.toCategory("TERM_LOAN"));
        assertNull(AiApplicationService.toCategory("UNKNOWN"));
        assertNull(AiApplicationService.toCategory(null));
    }
}
