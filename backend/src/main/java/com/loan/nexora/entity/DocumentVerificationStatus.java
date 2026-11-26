package com.loan.nexora.entity;

/**
 * Document-level pre-verification state. NOT a loan decision: REJECTED here means the officer
 * rejected this one document. AI itself only ever produces PROCESSING, PRE_VERIFIED,
 * NEEDS_REUPLOAD or REVIEW_REQUIRED.
 */
public enum DocumentVerificationStatus {
    PENDING,
    PROCESSING,
    PRE_VERIFIED,
    NEEDS_REUPLOAD,
    REVIEW_REQUIRED,
    REJECTED
}
