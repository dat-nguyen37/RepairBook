package com.repairbook.auth.application;

import com.repairbook.audit.application.AuditService;
import com.repairbook.auth.domain.User;
import com.repairbook.auth.domain.UserStatus;
import com.repairbook.auth.infrastructure.RefreshTokenRepository;
import com.repairbook.auth.infrastructure.UserRepository;
import com.repairbook.common.error.BusinessException;
import com.repairbook.common.security.CurrentUser;
import com.repairbook.common.security.Role;
import com.repairbook.employee.application.EmployeeService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class UserManagementService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmployeeService employeeService;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserManagementService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            EmployeeService employeeService,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.employeeService = employeeService;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public Optional<User> findByEmployeeId(Long employeeId, CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn không có quyền xem thông tin tài khoản này.",
                    HttpStatus.FORBIDDEN
            );
        }
        return userRepository.findByEmployeeId(employeeId);
    }

    @Transactional
    public User createUser(
            String username,
            String rawPassword,
            Role role,
            Long employeeId,
            CurrentUser currentUser
    ) {
        requireOwner(currentUser);
        String normalizedUsername = username.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(normalizedUsername)) {
            throw new BusinessException(
                    "USERNAME_DUPLICATE",
                    "Tên đăng nhập '" + normalizedUsername + "' đã tồn tại.",
                    HttpStatus.CONFLICT
            );
        }

        if (employeeId != null) {
            if (!employeeService.existsById(employeeId)) {
                throw new BusinessException(
                        "EMPLOYEE_NOT_FOUND",
                        "Không tìm thấy nhân viên có mã #" + employeeId + ".",
                        HttpStatus.NOT_FOUND
                );
            }
            if (userRepository.existsByEmployeeId(employeeId)) {
                throw new BusinessException(
                        "EMPLOYEE_ALREADY_HAS_ACCOUNT",
                        "Nhân viên này đã được gắn tài khoản đăng nhập.",
                        HttpStatus.CONFLICT
                );
            }
        }

        User saved = userRepository.save(new User(
                normalizedUsername,
                passwordEncoder.encode(rawPassword),
                role,
                employeeId,
                currentUser.userId()
        ));

        auditService.record(
                currentUser.userId(),
                "USER_CREATED",
                "USER",
                saved.getId(),
                null,
                userSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional
    public User updateUser(Long userId, UserStatus status, Role role, CurrentUser currentUser) {
        requireOwner(currentUser);
        User user = findUserOrThrow(userId);
        Map<String, Object> before = userSnapshot(user);

        if (user.getId().equals(currentUser.userId()) && status == UserStatus.LOCKED) {
            throw new BusinessException(
                    "CANNOT_LOCK_SELF",
                    "Bạn không thể tự khóa tài khoản của chính mình.",
                    HttpStatus.UNPROCESSABLE_ENTITY
            );
        }

        user.updateStatusAndRole(status, role, currentUser.userId());
        User saved = userRepository.save(user);

        if (saved.getStatus() == UserStatus.LOCKED) {
            refreshTokenRepository.revokeAllActiveByUserId(saved.getId(), Instant.now());
        }

        auditService.record(
                currentUser.userId(),
                "USER_UPDATED",
                "USER",
                saved.getId(),
                before,
                userSnapshot(saved),
                null
        );
        return saved;
    }

    @Transactional
    public void resetPassword(Long userId, String newPassword, CurrentUser currentUser) {
        if (!currentUser.isManagerOrOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Bạn không có quyền đặt lại mật khẩu.",
                    HttpStatus.FORBIDDEN
            );
        }
        User target = findUserOrThrow(userId);
        if (currentUser.role() == Role.MANAGER && target.getRole() == Role.OWNER) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Quản lý không được đặt lại mật khẩu của chủ cửa hàng.",
                    HttpStatus.FORBIDDEN
            );
        }

        target.changePassword(passwordEncoder.encode(newPassword), currentUser.userId());
        userRepository.save(target);
        refreshTokenRepository.revokeAllActiveByUserId(target.getId(), Instant.now());

        auditService.record(
                currentUser.userId(),
                "PASSWORD_RESET",
                "USER",
                target.getId(),
                null,
                Map.of("username", target.getUsername()),
                "Đặt lại mật khẩu bởi quản trị"
        );
    }

    private User findUserOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new BusinessException(
                        "USER_NOT_FOUND",
                        "Không tìm thấy tài khoản có mã #" + id + ".",
                        HttpStatus.NOT_FOUND
                ));
    }

    private void requireOwner(CurrentUser currentUser) {
        if (!currentUser.isOwner()) {
            throw new BusinessException(
                    "ACCESS_DENIED",
                    "Chỉ chủ cửa hàng mới được thực hiện thao tác này.",
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private Map<String, Object> userSnapshot(User u) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("username", u.getUsername());
        map.put("role", u.getRole().name());
        map.put("status", u.getStatus().name());
        map.put("employeeId", u.getEmployeeId());
        return map;
    }
}

