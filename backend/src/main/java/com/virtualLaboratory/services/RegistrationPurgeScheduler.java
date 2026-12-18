package com.virtualLaboratory.services;

import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Component
public class RegistrationPurgeScheduler {
    private static final Logger log = LoggerFactory.getLogger(RegistrationPurgeScheduler.class);

    private final UserRepository userRepository;
    private final DeanRegistrationService deanRegistrationService;
    private final int retentionDays;

    public RegistrationPurgeScheduler(
            UserRepository userRepository,
            DeanRegistrationService deanRegistrationService,
            @Value("${app.registration.rejected-retention-days:90}") int retentionDays) {
        this.userRepository = userRepository;
        this.deanRegistrationService = deanRegistrationService;
        this.retentionDays = retentionDays;
    }

    @Scheduled(fixedDelayString = "${app.registration.purge-interval-ms:86400000}")
    public void purgeExpiredRejectedRegistrations() {
        if (retentionDays <= 0) {
            return;
        }
        Instant cutoff = Instant.now().minus(retentionDays, ChronoUnit.DAYS);
        List<User> candidates = userRepository.findExpiredRejectedRegistrations(
            User.AccountStatus.REJECTED,
            List.of(User.Role.STUDENT, User.Role.TEACHER),
            cutoff
        );
        int purged = 0;
        for (User candidate : candidates) {
            try {
                if (deanRegistrationService.purgeExpiredRejectedStubIfZeroHistory(candidate.getId())) {
                    purged++;
                }
            } catch (Exception ex) {
                log.warn("Skipped scheduled purge for rejected userId={}: {}", candidate.getId(), ex.getMessage());
            }
        }
        if (purged > 0) {
            log.info("Purged {} expired zero-history rejected registration stub(s)", purged);
        }
    }
}
