package com.repairbook.auth.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.auth.domain.RefreshToken;
import com.repairbook.auth.domain.User;
import com.repairbook.auth.domain.UserStatus;
import com.repairbook.auth.infrastructure.RefreshTokenRepository;
import com.repairbook.auth.infrastructure.UserRepository;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.common.security.JwtService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuditService auditService;
    private final int maxFailedLogins;
    private final long lockDurationMinutes;

    public AuthService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            AuditService auditService,
            @Value("${app.security.max-failed-logins:5}") int maxFailedLogins,
            @Value("${app.security.lock-duration-minutes:15}") long lockDurationMinutes
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.auditService = auditService;
        this.maxFailedLogins = maxFailedLogins;
        this.lockDurationMinutes = lockDurationMinutes;
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public TokenPair login(String username, String password) {
        Instant now = Instant.now();
        User user = userRepository.findByUsernameIgnoreCase(username.trim())
                .orElseThrow(() -> invalidCredentials());

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new BusinessException(
                    "ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa. Vui lòng liên hệ chủ cửa hàng.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        if (user.isTemporarilyLocked(now)) {
            throw new BusinessException(
                    "ACCOUNT_TEMPORARILY_LOCKED",
                    "Tài khoản tạm thời bị khóa do đăng nhập sai nhiều lần. Vui lòng thử lại sau.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            user.recordFailedLogin(maxFailedLogins, lockDurationMinutes, now);
            userRepository.save(user);
            if (user.isTemporarilyLocked(now)) {
                throw new BusinessException(
                        "ACCOUNT_TEMPORARILY_LOCKED",
                        "Bạn đã nhập sai mật khẩu quá nhiều lần. Tài khoản tạm khóa trong " + lockDurationMinutes + " phút.",
                        HttpStatus.UNAUTHORIZED
                );
            }
            throw invalidCredentials();
        }

        user.recordSuccessfulLogin(now);
        userRepository.save(user);
        return issueTokenPair(user);
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public TokenPair refresh(String rawRefreshToken) {
        Instant now = Instant.now();
        String tokenHash = jwtService.hashRefreshToken(rawRefreshToken);

        RefreshToken existing = refreshTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException(
                        "INVALID_REFRESH_TOKEN",
                        "Phiên đăng nhập không hợp lệ. Vui lòng đăng nhập lại.",
                        HttpStatus.UNAUTHORIZED
                ));

        if (existing.isRevoked()) {
            // Phát hiện dùng lại refresh token đã xoay vòng -> thu hồi toàn bộ phiên của tài khoản
            refreshTokenRepository.revokeAllActiveByUserId(existing.getUserId(), now);
            auditService.record(
                    existing.getUserId(),
                    "REFRESH_TOKEN_REUSE_DETECTED",
                    "USER",
                    existing.getUserId(),
                    null,
                    Map.of("reusedTokenId", existing.getId()),
                    "Phát hiện sử dụng lại refresh token đã bị thu hồi"
            );
            throw new BusinessException(
                    "REFRESH_TOKEN_REUSED",
                    "Phiên đăng nhập đã bị thu hồi vì phát hiện sử dụng lại mã làm mới. Vui lòng đăng nhập lại.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        if (existing.isExpired(now)) {
            existing.revoke(now, null);
            refreshTokenRepository.save(existing);
            throw new BusinessException(
                    "REFRESH_TOKEN_EXPIRED",
                    "Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        User user = userRepository.findById(existing.getUserId())
                .orElseThrow(() -> new BusinessException(
                        "INVALID_REFRESH_TOKEN",
                        "Tài khoản không tồn tại.",
                        HttpStatus.UNAUTHORIZED
                ));

        if (user.getStatus() == UserStatus.LOCKED) {
            refreshTokenRepository.revokeAllActiveByUserId(user.getId(), now);
            throw new BusinessException(
                    "ACCOUNT_LOCKED",
                    "Tài khoản đã bị khóa.",
                    HttpStatus.UNAUTHORIZED
            );
        }

        String nextRawRefresh = jwtService.generateRefreshTokenValue();
        String nextHash = jwtService.hashRefreshToken(nextRawRefresh);
        RefreshToken replacement = refreshTokenRepository.save(
                new RefreshToken(user.getId(), nextHash, jwtService.calculateRefreshExpiry())
        );

        existing.revoke(now, replacement.getId());
        refreshTokenRepository.save(existing);

        CurrentUser currentUser = toCurrentUser(user);
        String accessToken = jwtService.generateAccessToken(currentUser);
        return new TokenPair(accessToken, nextRawRefresh, jwtService.accessTokenTtlSeconds(), user);
    }

    @Transactional
    public void logout(String rawRefreshToken, CurrentUser currentUser) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            return;
        }
        String hash = jwtService.hashRefreshToken(rawRefreshToken);
        refreshTokenRepository.findByTokenHash(hash).ifPresent(token -> {
            if (token.getUserId().equals(currentUser.userId()) && !token.isRevoked()) {
                token.revoke(Instant.now(), null);
                refreshTokenRepository.save(token);
            }
        });
    }

    @Transactional(readOnly = true)
    public User getCurrentAccount(CurrentUser currentUser) {
        return userRepository.findById(currentUser.userId())
                .orElseThrow(() -> new BusinessException(
                        "USER_NOT_FOUND",
                        "Không tìm thấy tài khoản.",
                        HttpStatus.NOT_FOUND
                ));
    }

    @Transactional
    public void changePassword(String currentPassword, String newPassword, CurrentUser currentUser) {
        User user = getCurrentAccount(currentUser);
        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessException(
                    "INVALID_CURRENT_PASSWORD",
                    "Mật khẩu hiện tại không đúng.",
                    HttpStatus.BAD_REQUEST
            );
        }

        user.changePassword(passwordEncoder.encode(newPassword), currentUser.userId());
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(user.getId(), Instant.now());

        auditService.record(
                currentUser.userId(),
                "PASSWORD_CHANGED",
                "USER",
                user.getId(),
                null,
                Map.of("username", user.getUsername()),
                null
        );
    }

    private TokenPair issueTokenPair(User user) {
        String rawRefresh = jwtService.generateRefreshTokenValue();
        String hash = jwtService.hashRefreshToken(rawRefresh);
        refreshTokenRepository.save(new RefreshToken(user.getId(), hash, jwtService.calculateRefreshExpiry()));

        CurrentUser currentUser = toCurrentUser(user);
        String accessToken = jwtService.generateAccessToken(currentUser);
        return new TokenPair(accessToken, rawRefresh, jwtService.accessTokenTtlSeconds(), user);
    }

    private CurrentUser toCurrentUser(User user) {
        return new CurrentUser(user.getId(), user.getUsername(), user.getRole(), user.getEmployeeId());
    }

    private BusinessException invalidCredentials() {
        return new BusinessException(
                "INVALID_CREDENTIALS",
                "Tên đăng nhập hoặc mật khẩu không đúng.",
                HttpStatus.UNAUTHORIZED
        );
    }
}

