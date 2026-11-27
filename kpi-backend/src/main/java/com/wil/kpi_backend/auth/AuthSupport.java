package com.wil.kpi_backend.auth;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

public final class AuthSupport {

    private AuthSupport() {
    }

    public static UUID currentUserId() {
        Jwt jwt = currentJwt();
        if (jwt == null || jwt.getSubject() == null) {
            return null;
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static UUID currentSessionId() {
        Jwt jwt = currentJwt();
        if (jwt == null || jwt.getId() == null) {
            return null;
        }
        try {
            return UUID.fromString(jwt.getId());
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static String currentRole() {
        Jwt jwt = currentJwt();
        return jwt == null ? null : jwt.getClaimAsString("role");
    }

    public static boolean hasRole(String role) {
        return role.equals(currentRole());
    }

    private static Jwt currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            return null;
        }
        return jwt;
    }
}
