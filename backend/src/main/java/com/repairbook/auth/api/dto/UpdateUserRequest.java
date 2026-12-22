package com.repairbook.auth.api.dto;

import com.repairbook.auth.domain.UserStatus;
import com.repairbook.common.security.Role;

public record UpdateUserRequest(
        UserStatus status,
        Role role
) {
}

