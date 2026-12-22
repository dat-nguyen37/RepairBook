package com.repairbook.auth.api;

import com.repairbook.auth.api.dto.CreateUserRequest;
import com.repairbook.auth.api.dto.ResetPasswordRequest;
import com.repairbook.auth.api.dto.UpdateUserRequest;
import com.repairbook.auth.api.dto.UserResponse;
import com.repairbook.auth.application.UserManagementService;
import com.repairbook.common.security.SecurityContextHelper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserManagementService userManagementService;
    private final AuthMapper authMapper;

    public UserController(UserManagementService userManagementService, AuthMapper authMapper) {
        this.userManagementService = userManagementService;
        this.authMapper = authMapper;
    }

    @GetMapping("/by-employee/{employeeId}")
    public ResponseEntity<UserResponse> getByEmployeeId(@PathVariable Long employeeId) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        return userManagementService.findByEmployeeId(employeeId, currentUser)
                .map(authMapper::toUserResponse)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var created = userManagementService.createUser(
                request.username(),
                request.password(),
                request.role(),
                request.employeeId(),
                currentUser
        );
        return authMapper.toUserResponse(created);
    }

    @PatchMapping("/{id}")
    public UserResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        var updated = userManagementService.updateUser(id, request.status(), request.role(), currentUser);
        return authMapper.toUserResponse(updated);
    }

    @PostMapping("/{id}/reset-password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @PathVariable Long id,
            @Valid @RequestBody ResetPasswordRequest request
    ) {
        var currentUser = SecurityContextHelper.requireCurrentUser();
        userManagementService.resetPassword(id, request.newPassword(), currentUser);
    }
}

