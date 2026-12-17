package com.virtualLaboratory.services;

import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Locale;
import java.util.Optional;

@Service
public class EmailReservationService {
    private static final Logger log = LoggerFactory.getLogger(EmailReservationService.class);

    private final EmailReservationRepository emailReservationRepository;
    private final UserRepository userRepository;

    public EmailReservationService(EmailReservationRepository emailReservationRepository,
                                   UserRepository userRepository) {
        this.emailReservationRepository = emailReservationRepository;
        this.userRepository = userRepository;
    }

    public static String normalizeEmail(String rawEmail) {
        if (rawEmail == null) {
            return null;
        }
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public EmailReservation claimForCollegeRequest(String rawEmail, Long requestId, Instant expiresAt) {
        return insertReservation(
            normalizeRequiredEmail(rawEmail),
            EmailReservation.OwnerType.COLLEGE_REQUEST,
            requestId,
            EmailReservation.Status.PENDING_REQUEST,
            expiresAt
        );
    }

    @Transactional
    public EmailReservation claimForUser(String rawEmail, Long userId, EmailReservation.Status status) {
        return insertReservation(
            normalizeRequiredEmail(rawEmail),
            EmailReservation.OwnerType.USER,
            userId,
            status,
            null
        );
    }

    @Transactional
    public void ensureUserReservationIdempotent(String rawEmail, Long userId, EmailReservation.Status expectedStatus) {
        String normalized = normalizeRequiredEmail(rawEmail);
        Optional<EmailReservation> existingOpt = emailReservationRepository.findByEmail(normalized);
        if (existingOpt.isEmpty()) {
            insertReservation(normalized, EmailReservation.OwnerType.USER, userId, expectedStatus, null);
            return;
        }
        EmailReservation existing = existingOpt.get();
        if (existing.getOwnerType() == EmailReservation.OwnerType.USER && userId.equals(existing.getOwnerId())) {
            if (existing.getStatus() != expectedStatus) {
                existing.setStatus(expectedStatus);
                existing.setExpiresAt(null);
                emailReservationRepository.saveAndFlush(existing);
            }
            return;
        }
        log.error(
            "Bootstrap/User email reservation conflict detected for userId={} with existing ownerType={} ownerId={}",
            userId, existing.getOwnerType(), existing.getOwnerId()
        );
        throw new ConflictException("Email is already reserved by another owner");
    }

    @Transactional
    public void transferCollegeRequestToUser(String rawEmail, Long requestId, Long userId) {
        String normalized = normalizeRequiredEmail(rawEmail);
        int updated = emailReservationRepository.transferOwnership(
            normalized,
            EmailReservation.OwnerType.COLLEGE_REQUEST,
            requestId,
            EmailReservation.OwnerType.USER,
            userId,
            EmailReservation.Status.ACTIVE_USER,
            null,
            Instant.now()
        );
        if (updated != 1) {
            throw new ConflictException("Email reservation ownership mismatch during college approval");
        }
    }

    @Transactional
    public void releaseCollegeRequestReservation(String rawEmail, Long requestId) {
        String normalized = normalizeRequiredEmail(rawEmail);
        int deleted = emailReservationRepository.deleteOwnedReservation(
            normalized,
            EmailReservation.OwnerType.COLLEGE_REQUEST,
            requestId
        );
        if (deleted != 1) {
            throw new ConflictException("Email reservation ownership mismatch during request release");
        }
    }

    @Transactional
    public void releaseUserReservation(String rawEmail, Long userId) {
        String normalized = normalizeRequiredEmail(rawEmail);
        int deleted = emailReservationRepository.deleteOwnedReservation(
            normalized,
            EmailReservation.OwnerType.USER,
            userId
        );
        if (deleted != 1) {
            throw new ConflictException("Email reservation ownership mismatch during user deletion");
        }
    }

    /**
     * Mandatory 1-transaction 3-step atomic email swap:
     * 1. INSERT new normalized email reservation
     * 2. UPDATE User.email + increment tokenVersion
     * 3. DELETE old email reservation owned by this USER
     */
    @Transactional
    public void swapUserEmail(User lockedUser, String newRawEmail) {
        String oldEmail = normalizeRequiredEmail(lockedUser.getEmail());
        String newEmail = normalizeRequiredEmail(newRawEmail);
        if (oldEmail.equals(newEmail)) {
            return;
        }

        EmailReservation.Status targetStatus = mapUserStatus(lockedUser.getAccountStatus());
        insertReservation(newEmail, EmailReservation.OwnerType.USER, lockedUser.getId(), targetStatus, null);

        lockedUser.setEmail(newEmail);
        lockedUser.incrementTokenVersion();
        try {
            userRepository.saveAndFlush(lockedUser);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email already in use", ex);
        }

        int deleted = emailReservationRepository.deleteOwnedReservation(
            oldEmail,
            EmailReservation.OwnerType.USER,
            lockedUser.getId()
        );
        if (deleted != 1) {
            throw new ConflictException("Previous email reservation ownership mismatch during email swap");
        }
    }

    public static EmailReservation.Status mapUserStatus(User.AccountStatus accountStatus) {
        if (accountStatus == null) {
            return EmailReservation.Status.ACTIVE_USER;
        }
        return switch (accountStatus) {
            case PENDING_APPROVAL -> EmailReservation.Status.PENDING_REQUEST;
            case ACTIVE, INACTIVE -> EmailReservation.Status.ACTIVE_USER;
            case REJECTED -> EmailReservation.Status.REJECTED_USER;
        };
    }

    private EmailReservation insertReservation(String normalizedEmail,
                                             EmailReservation.OwnerType ownerType,
                                             Long ownerId,
                                             EmailReservation.Status status,
                                             Instant expiresAt) {
        if (emailReservationRepository.existsById(normalizedEmail)) {
            throw new ConflictException("Email is already registered or reserved");
        }
        EmailReservation reservation = new EmailReservation();
        reservation.setEmail(normalizedEmail);
        reservation.setOwnerType(ownerType);
        reservation.setOwnerId(ownerId);
        reservation.setStatus(status);
        reservation.setExpiresAt(expiresAt);
        Instant now = Instant.now();
        reservation.setCreatedAt(now);
        reservation.setUpdatedAt(now);
        try {
            return emailReservationRepository.saveAndFlush(reservation);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email is already registered or reserved", ex);
        }
    }

    private String normalizeRequiredEmail(String rawEmail) {
        String normalized = normalizeEmail(rawEmail);
        if (normalized == null || normalized.isEmpty()) {
            throw new BadRequestException("Email must not be blank");
        }
        return normalized;
    }
}
