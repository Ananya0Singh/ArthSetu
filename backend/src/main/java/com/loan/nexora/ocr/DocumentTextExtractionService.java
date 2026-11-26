package com.loan.nexora.ocr;

import java.nio.file.Path;

/**
 * Replaceable text-extraction abstraction (PDF text layer, OCR for images/scans, or a cloud OCR
 * later). Implementations must NEVER throw: failures are reported via {@link ExtractionResult}.
 */
public interface DocumentTextExtractionService {

    ExtractionResult extract(Path file, String contentType);

    /** method is one of PDF_TEXT, OCR, NONE. */
    record ExtractionResult(boolean success, String text, String method, String message) {
        public static ExtractionResult failure(String message) {
            return new ExtractionResult(false, "", "NONE", message);
        }
    }
}
