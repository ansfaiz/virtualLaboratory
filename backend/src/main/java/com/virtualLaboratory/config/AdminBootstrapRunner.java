package com.virtualLaboratory.config;

import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * One-time startup bootstrap for the initial ADMIN account.
 * Runs only when zero ADMIN accounts exist and all required bootstrap
 * properties/environment variables are configured.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.name:${BOOTSTRAP_ADMIN_NAME:}}") String adminName,
            @Value("${app.bootstrap.admin.email:${BOOTSTRAP_ADMIN_EMAIL:}}") String adminEmail,
            @Value("${app.bootstrap.admin.password:${BOOTSTRAP_ADMIN_PASSWORD:}}") String adminPassword) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.countByRole(User.Role.ADMIN) > 0) {
            return;
        }
        if (isBlank(adminName) || isBlank(adminEmail) || isBlank(adminPassword)) {
            return;
        }
        String trimmedEmail = adminEmail.trim();
        String trimmedName = adminName.trim();
        if (adminPassword.length() < 8) {
            log.warn("Skipping initial ADMIN bootstrap: configured password must be at least 8 characters");
            return;
        }
        if (userRepository.findByEmail(trimmedEmail) != null) {
            log.warn("Skipping initial ADMIN bootstrap: an account with the configured email already exists");
            return;
        }

        User admin = new User();
        admin.setFullName(trimmedName);
        admin.setEmail(trimmedEmail);
        admin.setUsername(trimmedEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(User.Role.ADMIN);
        admin.setActive(true);
        admin.setTokenVersion(0);
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
