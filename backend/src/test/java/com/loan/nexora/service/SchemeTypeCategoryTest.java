package com.loan.nexora.service;

import com.loan.nexora.entity.SchemeType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SchemeTypeCategoryTest {
    @Test
    void categoriesMapToSchemeTypes() {
        assertTrue(SchemeType.EDUCATION_LOAN.matchesCategory("EDUCATION"));
        assertTrue(SchemeType.EDUCATION_LOAN.matchesCategory("education"));
        assertTrue(SchemeType.MICRO_FINANCE.matchesCategory("MICRO_FINANCE"));
        assertTrue(SchemeType.TERM_LOAN.matchesCategory("TERM_LOAN"));
    }

    @Test
    void wrongOrUnknownCategoryDoesNotMatch() {
        assertFalse(SchemeType.TERM_LOAN.matchesCategory("EDUCATION"));
        assertFalse(SchemeType.EDUCATION_LOAN.matchesCategory("MICRO_FINANCE"));
        assertFalse(SchemeType.TERM_LOAN.matchesCategory("SCHOLARSHIP"));
        assertFalse(SchemeType.TERM_LOAN.matchesCategory(null));
        assertTrue(SchemeType.fromCategory("garbage").isEmpty());
    }
}
