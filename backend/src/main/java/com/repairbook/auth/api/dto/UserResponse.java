package com.repairbook.auth.api.dto;

import com.repairbook.auth.domain.UserStatus;
import com.repairbook.common.security.Role;

import java.time.Instant;

public record UserResponse(
        Long id,
        String username,
        Role role,
        UserStatus status,
        Long employeeId,
        Instant lastLoginAt,
        Instant createdAt
) {
}

