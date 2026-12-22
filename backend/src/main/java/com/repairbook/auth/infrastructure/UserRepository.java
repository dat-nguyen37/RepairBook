package com.repairbook.auth.infrastructure;

import com.repairbook.auth.domain.User;
import com.repairbook.common.security.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsernameIgnoreCase(String username);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmployeeId(Long employeeId);

    boolean existsByRole(Role role);

    Optional<User> findByEmployeeId(Long employeeId);
}

