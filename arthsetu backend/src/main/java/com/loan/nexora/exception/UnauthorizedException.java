package com.loan.nexora.exception;

/**
 * Generic 401 for cases other than login failure (which uses
 * InvalidCredentialsException) — e.g. a missing/expired/malformed
 * token reaching a service method directly. Scaffolding: not yet
 * thrown anywhere in Phase 1, since the JWT filter + Spring Security
 * already produce 401s for those cases.
 */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
