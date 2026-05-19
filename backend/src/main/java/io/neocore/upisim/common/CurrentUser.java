package io.neocore.upisim.common;

import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {
    private CurrentUser() {}

    public static Long id() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getPrincipal() == null) {
            throw ApiException.unauthorized("Not authenticated");
        }
        return (Long) auth.getPrincipal();
    }
}
