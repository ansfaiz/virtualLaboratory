package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.college.CollegeRegisterRequest;
import com.virtualLaboratory.dto.college.CollegeRegistrationResponse;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

@Service
public class CollegeRegistrationService {
    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRequestRepository requestRepository;
    private final EmailReservationService emailReservationService;
    private final PasswordEncoder passwordEncoder;
    private final long expiryDays;

    public CollegeRegistrationService(
            CollegeRepository collegeRepository,
            CollegeRegistrationRequestRepository requestRepository,
            EmailReservationService emailReservationService,
            PasswordEncoder passwordEncoder,
            @Value("${app.college-registration.expiry-days:30}") long expiryDays) {
        this.collegeRepository = collegeRepository;
        this.requestRepository = requestRepository;
        this.emailReservationService = emailReservationService;
        this.passwordEncoder = passwordEncoder;
        this.expiryDays = expiryDays;
    }

    @Transactional
    public CollegeRegistrationResponse register(CollegeRegisterRequest request) {
        String normalizedCode = request.collegeCode().trim().toUpperCase(Locale.ROOT);
        String normalizedOfficialEmail = EmailReservationService.normalizeEmail(request.officialEmail());
        String normalizedApplicantEmail = EmailReservationService.normalizeEmail(request.applicantEmail());

        if (collegeRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("A college with this code is already registered");
        }
        if (collegeRepository.existsByOfficialEmailIgnoreCase(normalizedOfficialEmail)) {
            throw new ConflictException("A college with this official email is already registered");
        }
        if (requestRepository.existsByCollegeCodeIgnoreCaseAndStatus(
                normalizedCode, CollegeRegistrationRequest.Status.PENDING)) {
            throw new ConflictException("A pending registration request with this college code already exists");
        }

        Instant now = Instant.now();
        Instant expiresAt = now.plus(expiryDays, ChronoUnit.DAYS);

        CollegeRegistrationRequest entity = new CollegeRegistrationRequest();
        entity.setCollegeName(request.collegeName().trim());
        entity.setCollegeCode(normalizedCode);
        entity.setOfficialEmail(normalizedOfficialEmail);
        entity.setWebsiteUrl(trimToNull(request.websiteUrl()));
        entity.setAddress(trimToNull(request.address()));
        entity.setApplicantName(request.applicantName().trim());
        entity.setApplicantEmail(normalizedApplicantEmail);
        entity.setApplicantPasswordHash(passwordEncoder.encode(request.applicantPassword()));
        entity.setApplicantDesignation(trimToNull(request.applicantDesignation()));
        entity.setApplicantPhone(trimToNull(request.applicantPhone()));
        entity.setStatus(CollegeRegistrationRequest.Status.PENDING);
        entity.setExpiresAt(expiresAt);
        entity.setCreatedAt(now);

        CollegeRegistrationRequest saved;
        try {
            saved = requestRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("A pending registration request with this college code already exists", ex);
        }

        // Claims applicant_email (never official_email) in email_reservations PK
        emailReservationService.claimForCollegeRequest(normalizedApplicantEmail, saved.getId(), expiresAt);

        return new CollegeRegistrationResponse(
            saved.getId(),
            saved.getCollegeName(),
            saved.getCollegeCode(),
            saved.getStatus().name(),
            saved.getExpiresAt(),
            saved.getCreatedAt()
        );
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
