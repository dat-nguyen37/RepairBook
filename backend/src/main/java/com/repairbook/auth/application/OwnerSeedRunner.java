package com.repairbook.auth.application;

import com.repairbook.auth.domain.User;
import com.repairbook.auth.infrastructure.UserRepository;
import com.repairbook.common.security.Role;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Component
public class OwnerSeedRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OwnerSeedRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean enabled;
    private final String ownerUsername;
    private final String ownerPassword;

    public OwnerSeedRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.seed.enabled:true}") boolean enabled,
            @Value("${app.seed.owner-username:owner}") String ownerUsername,
            @Value("${app.seed.owner-password:Owner@123456}") String ownerPassword
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.enabled = enabled;
        this.ownerUsername = ownerUsername;
        this.ownerPassword = ownerPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!enabled || userRepository.existsByRole(Role.OWNER)) {
            return;
        }
        String username = ownerUsername.trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            return;
        }
        userRepository.save(new User(
                username,
                passwordEncoder.encode(ownerPassword),
                Role.OWNER,
                null,
                null
        ));
        log.info("Đã khởi tạo tài khoản chủ cửa hàng mặc định: '{}'", username);
    }
}

