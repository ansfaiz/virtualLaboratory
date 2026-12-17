package com.virtualLaboratory.config;

import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * One-time startup bootstrap for the initial GLOBAL_ADMIN account.
 * Also idempotently verifies/claims EmailReservation for any existing GLOBAL_ADMIN.
 */
@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminBootstrapRunner.class);

    private final UserRepository userRepository;
    private final EmailReservationService emailReservationService;
    private final PasswordEncoder passwordEncoder;
    private final String adminName;
    private final String adminEmail;
    private final String adminPassword;

    public AdminBootstrapRunner(
            UserRepository userRepository,
            EmailReservationService emailReservationService,
            PasswordEncoder passwordEncoder,
            @Value("${app.bootstrap.admin.name:${BOOTSTRAP_ADMIN_NAME:}}") String adminName,
            @Value("${app.bootstrap.admin.email:${BOOTSTRAP_ADMIN_EMAIL:}}") String adminEmail,
            @Value("${app.bootstrap.admin.password:${BOOTSTRAP_ADMIN_PASSWORD:}}") String adminPassword) {
        this.userRepository = userRepository;
        this.emailReservationService = emailReservationService;
        this.passwordEncoder = passwordEncoder;
        this.adminName = adminName;
        this.adminEmail = adminEmail;
        this.adminPassword = adminPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<User> existingGlobalAdmins = userRepository.findByRole(User.Role.GLOBAL_ADMIN);
        if (!existingGlobalAdmins.isEmpty()) {
            for (User existing : existingGlobalAdmins) {
                if (existing.getEmail() != null && !existing.getEmail().isBlank()) {
                    emailReservationService.ensureUserReservationIdempotent(
                        existing.getEmail(),
                        existing.getId(),
                        EmailReservationService.mapUserStatus(existing.getAccountStatus())
                    );
                }
            }
            return;
        }
        if (isBlank(adminName) || isBlank(adminEmail) || isBlank(adminPassword)) {
            return;
        }
        String normalizedEmail = EmailReservationService.normalizeEmail(adminEmail);
        String trimmedName = adminName.trim();
        if (adminPassword.length() < 8) {
            log.warn("Skipping initial GLOBAL_ADMIN bootstrap: configured password must be at least 8 characters");
            return;
        }
        if (userRepository.findWithCollegeByEmailIgnoreCase(normalizedEmail).isPresent()) {
            log.warn("Skipping initial GLOBAL_ADMIN bootstrap: an account with the configured email already exists");
            return;
        }

        User admin = new User();
        admin.setCollege(null);
        admin.setFullName(trimmedName);
        admin.setEmail(normalizedEmail);
        admin.setPassword(passwordEncoder.encode(adminPassword));
        admin.setRole(User.Role.GLOBAL_ADMIN);
        admin.setAccountStatus(User.AccountStatus.ACTIVE);
        admin.setTokenVersion(0);
        User saved = userRepository.save(admin);

        emailReservationService.claimForUser(normalizedEmail, saved.getId(), EmailReservation.Status.ACTIVE_USER);
        log.info("Bootstrapped initial GLOBAL_ADMIN account");
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
