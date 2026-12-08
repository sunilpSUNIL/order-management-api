package com.portfolio.orders.order;

import org.springframework.security.core.Authentication;

public record CurrentUser(String username, boolean admin) {

    public static CurrentUser from(Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return new CurrentUser(authentication.getName(), admin);
    }
}
