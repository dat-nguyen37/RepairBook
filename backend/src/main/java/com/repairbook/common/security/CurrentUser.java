package com.repairbook.common.security;

public record CurrentUser(
        long userId,
        String username,
        Role role,
        Long employeeId
) {
    public boolean isOwner() {
        return role == Role.OWNER;
    }

    public boolean isManagerOrOwner() {
        return role == Role.OWNER || role == Role.MANAGER;
    }
}

