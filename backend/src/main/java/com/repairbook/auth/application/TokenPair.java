package com.repairbook.auth.application;

import com.repairbook.auth.domain.User;

public record TokenPair(
        String accessToken,
        String refreshToken,
        long expiresInSeconds,
        User user
) {
}

