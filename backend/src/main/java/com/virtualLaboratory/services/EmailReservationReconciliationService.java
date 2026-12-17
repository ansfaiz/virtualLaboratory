package com.virtualLaboratory.services;

import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Service
public class EmailReservationReconciliationService {
    private static final Logger log = LoggerFactory.getLogger(EmailReservationReconciliationService.class);
    private static final int EXPIRY_BATCH_SIZE = 100;

    private final CollegeRegistrationRequestRepository requestRepository;
    private final EmailReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final EmailReservationService emailReservationService;
    private final TransactionTemplate transactionTemplate;

    public EmailReservationReconciliationService(CollegeRegistrationRequestRepository requestRepository,
                                                 EmailReservationRepository reservationRepository,
                                                 UserRepository userRepository,
                                                 EmailReservationService emailReservationService,
                                                 TransactionTemplate transactionTemplate) {
        this.requestRepository = requestRepository;
        this.reservationRepository = reservationRepository;
        this.userRepository = userRepository;
        this.emailReservationService = emailReservationService;
        this.transactionTemplate = transactionTemplate;
    }

    @Scheduled(fixedDelayString = "${app.college-registration.reconcile-interval-ms:3600000}")
    public void runScheduledHousekeeping() {
        expireStalePendingRequests();
        reconcileReservations();
    }

    public int expireStalePendingRequests() {
        int expiredCount = 0;
        while (true) {
            Instant now = Instant.now();
            List<Long> candidateIds = requestRepository.findExpiredPendingIds(
                CollegeRegistrationRequest.Status.PENDING,
                now,
                PageRequest.of(0, EXPIRY_BATCH_SIZE)
            );
            if (candidateIds.isEmpty()) {
                break;
            }
            boolean anyExpiredInBatch = false;
            for (Long requestId : candidateIds) {
                Boolean expired = transactionTemplate.execute(status -> expireSingleRequest(requestId));
                if (Boolean.TRUE.equals(expired)) {
                    expiredCount++;
                    anyExpiredInBatch = true;
                }
            }
            if (!anyExpiredInBatch) {
                break;
            }
        }
        return expiredCount;
    }

    /**
     * Defense-in-depth 6-point audit & deterministic repair across COLLEGE_REQUEST and USER paths.
     * Never deletes REJECTED_USER claims automatically and flags ambiguous conflicts for manual review.
     */
    public ReconciliationReport reconcileReservations() {
        List<String> reservationEmails = reservationRepository.findAll().stream()
            .map(EmailReservation::getEmail)
            .toList();

        int repairedCount = 0;
        List<String> flaggedAnomalies = new ArrayList<>();

        for (String email : reservationEmails) {
            Outcome outcome = transactionTemplate.execute(status -> reconcileSingleReservation(email));
            if (outcome != null) {
                if (outcome.repaired()) {
                    repairedCount++;
                }
                if (outcome.anomaly() != null) {
                    flaggedAnomalies.add(outcome.anomaly());
                }
            }
        }
        return new ReconciliationReport(reservationEmails.size(), repairedCount, flaggedAnomalies);
    }

    private boolean expireSingleRequest(Long requestId) {
        CollegeRegistrationRequest req = requestRepository.findLockedById(requestId).orElse(null);
        if (req == null || req.getStatus() != CollegeRegistrationRequest.Status.PENDING) {
            return false;
        }
        Instant now = Instant.now();
        if (req.getExpiresAt() == null || !req.getExpiresAt().isBefore(now)) {
            return false;
        }
        req.setStatus(CollegeRegistrationRequest.Status.EXPIRED);
        requestRepository.save(req);
        emailReservationService.releaseCollegeRequestReservation(req.getApplicantEmail(), req.getId());
        log.info("Expired stale CollegeRegistrationRequest id={} and released reservation", req.getId());
        return true;
    }

    private Outcome reconcileSingleReservation(String email) {
        EmailReservation claim = reservationRepository.findByEmail(email).orElse(null);
        if (claim == null) {
            return Outcome.clean();
        }

        if (claim.getOwnerType() == EmailReservation.OwnerType.COLLEGE_REQUEST) {
            return reconcileCollegeRequestClaim(claim);
        }
        return reconcileUserClaim(claim);
    }

    private Outcome reconcileCollegeRequestClaim(EmailReservation claim) {
        CollegeRegistrationRequest req = requestRepository.findLockedById(claim.getOwnerId()).orElse(null);
        if (req == null) {
            // Point 1: missing parent owner. Only delete if no live User owns this email.
            if (userRepository.findWithCollegeByEmailIgnoreCase(claim.getEmail()).isPresent()) {
                String msg = "Manual reconciliation required: orphan COLLEGE_REQUEST claim "
                    + claim.getEmail() + " matches existing User";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            reservationRepository.delete(claim);
            log.warn("Removed orphan COLLEGE_REQUEST reservation for missing request id={}", claim.getOwnerId());
            return Outcome.fixed();
        }

        // Point 4: normalized applicant_email must match claim.email (never official_email)
        String normalizedApplicant = EmailReservationService.normalizeEmail(req.getApplicantEmail());
        if (!claim.getEmail().equals(normalizedApplicant)) {
            String msg = "Manual reconciliation required: claim email mismatch on CollegeRegistrationRequest id="
                + req.getId();
            log.error(msg);
            return Outcome.flagged(msg);
        }

        // Point 6 & Point 5: lifecycle vs ownership
        if (req.getStatus() == CollegeRegistrationRequest.Status.PENDING) {
            if (req.getExpiresAt() != null && req.getExpiresAt().isBefore(Instant.now())) {
                req.setStatus(CollegeRegistrationRequest.Status.EXPIRED);
                requestRepository.save(req);
                reservationRepository.delete(claim);
                return Outcome.fixed();
            }
            if (claim.getStatus() != EmailReservation.Status.PENDING_REQUEST) {
                claim.setStatus(EmailReservation.Status.PENDING_REQUEST);
                reservationRepository.save(claim);
                return Outcome.fixed();
            }
            return Outcome.clean();
        }

        if (req.getStatus() == CollegeRegistrationRequest.Status.REJECTED
            || req.getStatus() == CollegeRegistrationRequest.Status.CANCELLED
            || req.getStatus() == CollegeRegistrationRequest.Status.EXPIRED) {
            if (userRepository.findWithCollegeByEmailIgnoreCase(claim.getEmail()).isPresent()) {
                String msg = "Manual reconciliation required: terminal CollegeRegistrationRequest id="
                    + req.getId() + " retains claim while User exists";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            reservationRepository.delete(claim);
            log.warn("Cleaned leftover COLLEGE_REQUEST reservation on terminal request id={}", req.getId());
            return Outcome.fixed();
        }

        if (req.getStatus() == CollegeRegistrationRequest.Status.APPROVED) {
            // Point 6: APPROVED requires ownership transfer to USER. Repair only if unambiguous Dean exists.
            if (req.getApprovedCollege() == null) {
                String msg = "Manual reconciliation required: APPROVED CollegeRegistrationRequest id="
                    + req.getId() + " has null approvedCollege";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            User matchingUser = userRepository.findWithCollegeByEmailIgnoreCase(claim.getEmail()).orElse(null);
            if (matchingUser == null
                || matchingUser.getRole() != User.Role.DEAN
                || matchingUser.getCollege() == null
                || !req.getApprovedCollege().getId().equals(matchingUser.getCollege().getId())
                || (matchingUser.getAccountStatus() != User.AccountStatus.ACTIVE
                    && matchingUser.getAccountStatus() != User.AccountStatus.INACTIVE)) {
                String msg = "Manual reconciliation required: APPROVED request id=" + req.getId()
                    + " still holds COLLEGE_REQUEST claim without unambiguous matching Dean";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            if (reservationRepository.findByOwnerTypeAndOwnerId(EmailReservation.OwnerType.USER, matchingUser.getId())
                .filter(other -> !other.getEmail().equals(claim.getEmail()))
                .isPresent()) {
                String msg = "Manual reconciliation required: APPROVED request id=" + req.getId()
                    + " collides with another USER reservation";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            int updated = reservationRepository.transferOwnership(
                claim.getEmail(),
                EmailReservation.OwnerType.COLLEGE_REQUEST,
                req.getId(),
                EmailReservation.OwnerType.USER,
                matchingUser.getId(),
                EmailReservationService.mapUserStatus(matchingUser.getAccountStatus()),
                null,
                Instant.now()
            );
            if (updated == 1) {
                log.error("HIGH-SEVERITY REPAIR: transferred missed APPROVED request id={} claim to DEAN userId={}",
                    req.getId(), matchingUser.getId());
                return Outcome.fixed();
            }
            String msg = "Manual reconciliation required: failed atomic transfer repair for request id=" + req.getId();
            log.error(msg);
            return Outcome.flagged(msg);
        }

        return Outcome.clean();
    }

    private Outcome reconcileUserClaim(EmailReservation claim) {
        User user = userRepository.findLockedById(claim.getOwnerId()).orElse(null);
        if (user == null) {
            if (userRepository.findWithCollegeByEmailIgnoreCase(claim.getEmail()).isPresent()) {
                String msg = "Manual reconciliation required: orphan USER claim "
                    + claim.getEmail() + " matches another User";
                log.error(msg);
                return Outcome.flagged(msg);
            }
            reservationRepository.delete(claim);
            log.warn("Removed orphan USER reservation for missing userId={}", claim.getOwnerId());
            return Outcome.fixed();
        }

        // Point 4: normalized user email must match claim.email
        String normalizedUserEmail = EmailReservationService.normalizeEmail(user.getEmail());
        if (!claim.getEmail().equals(normalizedUserEmail)) {
            String msg = "Manual reconciliation required: User id=" + user.getId()
                + " email does not match EmailReservation";
            log.error(msg);
            return Outcome.flagged(msg);
        }

        // Point 5: reservation status must match user account status (preserve REJECTED_USER claims)
        EmailReservation.Status expectedStatus = EmailReservationService.mapUserStatus(user.getAccountStatus());
        if (claim.getStatus() != expectedStatus) {
            claim.setStatus(expectedStatus);
            claim.setExpiresAt(null);
            reservationRepository.save(claim);
            log.warn("Synchronized EmailReservation status for userId={} to {}", user.getId(), expectedStatus);
            return Outcome.fixed();
        }
        return Outcome.clean();
    }

    private record Outcome(boolean repaired, String anomaly) {
        static Outcome clean() {
            return new Outcome(false, null);
        }

        static Outcome fixed() {
            return new Outcome(true, null);
        }

        static Outcome flagged(String anomaly) {
            return new Outcome(false, anomaly);
        }
    }

    public record ReconciliationReport(int checkedCount, int repairedCount, List<String> flaggedAnomalies) {
    }
}
