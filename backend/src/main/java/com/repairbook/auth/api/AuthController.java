package com.repairbook.auth.api;

import com.repairbook.auth.api.dto.ChangePasswordRequest;
import com.repairbook.auth.api.dto.LoginRequest;
import com.repairbook.auth.api.dto.LogoutRequest;
import com.repairbook.auth.api.dto.RefreshRequest;
import com.repairbook.auth.api.dto.TokenResponse;
import com.repairbook.auth.api.dto.UserResponse;
import com.repairbook.auth.application.AuthService;
import com.repairbook.auth.application.TokenPair;
import com.repairbook.common.security.SecurityContextHelper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;
    private final AuthMapper authMapper;

    public AuthController(AuthService authService, AuthMapper authMapper) {
        this.authService = authService;
        this.authMapper = authMapper;
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        TokenPair pair = authService.login(request.username(), request.password());
        return toTokenResponse(pair);
    }

    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        TokenPair pair = authService.refresh(request.refreshToken());
        return toTokenResponse(pair);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        authService.logout(request != null ? request.refreshToken() : null, currentUser);
    }

    @GetMapping("/me")
    public UserResponse me() {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return authMapper.toUserResponse(authService.getCurrentAccount(currentUser));
    }

    @PostMapping("/change-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@Valid @RequestBody ChangePasswordRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        authService.changePassword(request.currentPassword(), request.newPassword(), currentUser);
    }

    private TokenResponse toTokenResponse(TokenPair pair) {
        return new TokenResponse(
                pair.accessToken(),
                pair.refreshToken(),
                "Bearer",
                pair.expiresInSeconds(),
                authMapper.toUserResponse(pair.user())
        );
    }
}

