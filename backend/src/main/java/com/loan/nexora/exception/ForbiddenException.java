package com.loan.nexora.exception;

/**
 * Generic 403 for authenticated-but-not-permitted actions. Scaffolding
 * for future roles (Loan Officer, Admin) — Phase 1 only has the
 * CUSTOMER role, and ownership violations there intentionally surface
 * as ResourceNotFoundException (404) rather than 403, so as not to
 * reveal that another customer's resource exists.
 */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
