package com.loan.nexora.security;

import com.loan.nexora.entity.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Single place to resolve "who is making this request".
 * Every controller/service that needs the current customer must go
 * through here — never trust a user id supplied by the client.
 */
@Component
public class AuthenticatedUserProvider {

    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails)) {
            throw new IllegalStateException("No authenticated user found in security context");
        }
        return ((CustomUserDetails) authentication.getPrincipal()).getUser();
    }
}
