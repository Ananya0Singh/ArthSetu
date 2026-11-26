package com.loan.nexora.service;

import com.loan.nexora.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class DocumentFileValidatorTest {

    @Test
    void acceptsRealPdf() {
        var f = new MockMultipartFile("file", "income.pdf", "application/pdf", "%PDF-1.4 hello".getBytes());
        assertEquals("income.pdf", DocumentFileValidator.validate(f));
    }

    @Test
    void rejectsEmptyAndUnsupportedAndSpoofedFiles() {
        assertThrows(BadRequestException.class, () -> DocumentFileValidator.validate(
                new MockMultipartFile("file", "a.pdf", "application/pdf", new byte[0])));
        assertThrows(BadRequestException.class, () -> DocumentFileValidator.validate(
                new MockMultipartFile("file", "a.exe", "application/octet-stream", "MZ....".getBytes())));
        assertThrows(BadRequestException.class, () -> DocumentFileValidator.validate(
                new MockMultipartFile("file", "fake.pdf", "application/pdf", "not a pdf".getBytes())));
    }

    @Test
    void sanitizesPathTricks() {
        assertEquals("passwd.pdf", DocumentFileValidator.sanitize("../../etc/passwd.pdf"));
    }
}
