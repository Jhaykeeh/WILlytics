package com.wil.kpi_backend.auth.dto;

import com.wil.kpi_backend.common.enums.Role;

import java.util.UUID;

public record AuthResponse(
        UUID id,
        String username,
        String name,
        String email,
        Role role,
        boolean mustChangePassword
) {
}
