package com.loan.nexora.entity;

/** Final, human, document-level decision. Never changes the loan application's status. */
public enum OfficerDocumentDecision {
    VERIFIED,
    REJECTED,
    REQUEST_REUPLOAD
}
