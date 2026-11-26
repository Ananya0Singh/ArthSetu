package com.loan.nexora.entity;

/** State of the loan ACCOUNT (post-approval). Distinct from ApplicationStatus (the application workflow). */
public enum LoanAccountStatus {
    APPROVED, DISBURSED, ACTIVE, PARTIALLY_PAID, COMPLETED, OVERDUE, CLOSED
}
