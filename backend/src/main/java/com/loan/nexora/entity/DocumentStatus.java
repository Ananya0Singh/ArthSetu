package com.loan.nexora.entity;

public enum DocumentStatus {
    // Reserved for a future "required documents" checklist view where a
    // document has not been uploaded yet; no Document row exists for it,
    // so this value is not currently written by any code.
    NOT_UPLOADED,
    UPLOADED,
    // Scaffolding for the future OCR/verification pipeline.
    PROCESSING,
    // Phase 8: VERIFIED / REJECTED / REUPLOAD_REQUESTED are set ONLY by a loan officer's final document decision, never by AI.
    VERIFIED,
    REJECTED,
    REUPLOAD_REQUESTED
}
