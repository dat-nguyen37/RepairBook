package com.repairbook.common.security;

import com.repairbook.common.error.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityContextHelper {

    private SecurityContextHelper() {
    }

    public static CurrentUser requireCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CurrentUser currentUser)) {
            throw new BusinessException(
                    "UNAUTHORIZED",
                    "Bạn chưa đăng nhập hoặc phiên đăng nhập đã hết hạn.",
                    HttpStatus.UNAUTHORIZED
            );
        }
        return currentUser;
    }
}

