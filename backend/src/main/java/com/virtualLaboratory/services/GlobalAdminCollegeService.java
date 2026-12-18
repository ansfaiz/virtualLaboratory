package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.college.CollegeDTO;
import com.virtualLaboratory.dto.college.CollegeRegistrationRequestDTO;
import com.virtualLaboratory.dto.college.CollegeRejectRequest;
import com.virtualLaboratory.dto.college.CollegeSuspendRequest;
import com.virtualLaboratory.dto.college.DeanAppointmentDTO;
import com.virtualLaboratory.dto.college.DeanTransferRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.notifications.NotificationEvent;
import com.virtualLaboratory.notifications.NotificationPort;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class GlobalAdminCollegeService {
    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRequestRepository requestRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SubmissionRepository submissionRepository;
    private final SectionRepository sectionRepository;
    private final AssignmentRepository assignmentRepository;
    private final CurrentUserService currentUserService;
    private final EmailReservationService emailReservationService;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final NotificationPort notificationPort;

    public GlobalAdminCollegeService(CollegeRepository collegeRepository,
                                     CollegeRegistrationRequestRepository requestRepository,
                                     DeanAppointmentRepository deanAppointmentRepository,
                                     UserRepository userRepository,
                                     StudentRepository studentRepository,
                                     TeacherRepository teacherRepository,
                                     SubmissionRepository submissionRepository,
                                     SectionRepository sectionRepository,
                                     AssignmentRepository assignmentRepository,
                                     CurrentUserService currentUserService,
                                     EmailReservationService emailReservationService,
                                     PasswordEncoder passwordEncoder,
                                     UserMapper userMapper,
                                     NotificationPort notificationPort) {
        this.collegeRepository = collegeRepository;
        this.requestRepository = requestRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.submissionRepository = submissionRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.currentUserService = currentUserService;
        this.emailReservationService = emailReservationService;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
        this.notificationPort = notificationPort;
    }

    @Transactional(readOnly = true)
    public Page<CollegeRegistrationRequestDTO> listRequests(String status, Pageable pageable) {
        if (status != null && !status.isBlank()) {
            CollegeRegistrationRequest.Status parsed = parseRequestStatus(status);
            return requestRepository.findByStatus(parsed, pageable).map(this::toRequestDto);
        }
        return requestRepository.findAll(pageable).map(this::toRequestDto);
    }

    @Transactional(readOnly = true)
    public CollegeRegistrationRequestDTO getRequest(Long id) {
        CollegeRegistrationRequest req = requestRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College registration request not found"));
        return toRequestDto(req);
    }

    @Transactional
    public CollegeDTO approveRequest(Long id) {
        User globalAdmin = requireGlobalAdmin();
        CollegeRegistrationRequest req = requestRepository.findLockedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College registration request not found"));

        if (req.getStatus() != CollegeRegistrationRequest.Status.PENDING) {
            throw new ConflictException("College registration request has already been processed");
        }
        Instant now = Instant.now();
        if (req.getExpiresAt() != null && !req.getExpiresAt().isAfter(now)) {
            throw new ConflictException("College registration request has expired");
        }

        String normalizedCode = req.getCollegeCode().trim().toUpperCase(Locale.ROOT);
        String normalizedOfficialEmail = EmailReservationService.normalizeEmail(req.getOfficialEmail());
        String normalizedApplicantEmail = EmailReservationService.normalizeEmail(req.getApplicantEmail());

        if (collegeRepository.existsByCodeIgnoreCase(normalizedCode)) {
            throw new ConflictException("A college with this code already exists");
        }
        if (collegeRepository.existsByOfficialEmailIgnoreCase(normalizedOfficialEmail)) {
            throw new ConflictException("A college with this official email already exists");
        }

        College college = new College();
        college.setName(req.getCollegeName());
        college.setCode(normalizedCode);
        college.setOfficialEmail(normalizedOfficialEmail);
        college.setWebsiteUrl(req.getWebsiteUrl());
        college.setAddress(req.getAddress());
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(globalAdmin);
        college.setApprovedAt(now);

        College savedCollege;
        try {
            savedCollege = collegeRepository.saveAndFlush(college);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("College code or official email conflicts with an existing college", ex);
        }

        User deanUser = new User();
        deanUser.setCollege(savedCollege);
        deanUser.setFullName(req.getApplicantName());
        deanUser.setEmail(normalizedApplicantEmail);
        deanUser.setPassword(req.getApplicantPasswordHash());
        deanUser.setRole(User.Role.DEAN);
        deanUser.setAccountStatus(User.AccountStatus.ACTIVE);
        deanUser.setTokenVersion(0);

        User savedDean;
        try {
            savedDean = userRepository.saveAndFlush(deanUser);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Applicant email conflicts with an existing user", ex);
        }

        emailReservationService.transferCollegeRequestToUser(normalizedApplicantEmail, req.getId(), savedDean.getId());

        DeanAppointment appointment = new DeanAppointment();
        appointment.setCollege(savedCollege);
        appointment.setUser(savedDean);
        appointment.setDesignation(req.getApplicantDesignation() != null && !req.getApplicantDesignation().isBlank()
            ? req.getApplicantDesignation()
            : "Dean");
        appointment.setActive(true);
        appointment.setAppointedBy(globalAdmin);
        appointment.setAppointedAt(now);
        DeanAppointment savedAppointment = deanAppointmentRepository.saveAndFlush(appointment);

        req.setStatus(CollegeRegistrationRequest.Status.APPROVED);
        req.setReviewedBy(globalAdmin);
        req.setReviewedAt(now);
        req.setApprovedCollege(savedCollege);
        requestRepository.save(req);

        notificationPort.publish(new NotificationEvent(
            savedCollege.getId(),
            savedDean.getId(),
            NotificationEvent.COLLEGE_APPROVED,
            "College Approved",
            savedCollege.getName() + " has been approved. Create your college departments to open Student & Teacher registration.",
            "/dean/departments",
            "college-approved:" + savedCollege.getId() + ":dean:" + savedDean.getId()
        ));

        return toCollegeDto(savedCollege, savedAppointment);
    }

    @Transactional
    public CollegeRegistrationRequestDTO rejectRequest(Long id, CollegeRejectRequest request) {
        User globalAdmin = requireGlobalAdmin();
        CollegeRegistrationRequest req = requestRepository.findLockedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College registration request not found"));

        if (req.getStatus() != CollegeRegistrationRequest.Status.PENDING) {
            throw new ConflictException("College registration request has already been processed");
        }

        req.setStatus(CollegeRegistrationRequest.Status.REJECTED);
        req.setRejectionReason(request.rejectionReason().trim());
        req.setReviewedBy(globalAdmin);
        req.setReviewedAt(Instant.now());
        CollegeRegistrationRequest saved = requestRepository.save(req);

        emailReservationService.releaseCollegeRequestReservation(req.getApplicantEmail(), req.getId());
        return toRequestDto(saved);
    }

    @Transactional(readOnly = true)
    public Page<CollegeDTO> listColleges(String status, Pageable pageable) {
        Page<College> page;
        if (status != null && !status.isBlank()) {
            page = collegeRepository.findByStatus(parseCollegeStatus(status), pageable);
        } else {
            page = collegeRepository.findAll(pageable);
        }
        return page.map(c -> toCollegeDto(
            c,
            deanAppointmentRepository.findFirstByCollegeIdAndActiveTrue(c.getId()).orElse(null)
        ));
    }

    @Transactional(readOnly = true)
    public CollegeDTO getCollege(Long id) {
        College college = collegeRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College not found"));
        DeanAppointment activeDean = deanAppointmentRepository.findFirstByCollegeIdAndActiveTrue(id).orElse(null);
        return toCollegeDto(college, activeDean);
    }

    @Transactional
    public CollegeDTO suspendCollege(Long id, CollegeSuspendRequest request) {
        College college = collegeRepository.findLockedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College not found"));
        if (college.getStatus() == College.Status.SUSPENDED) {
            throw new ConflictException("College is already suspended");
        }
        college.setStatus(College.Status.SUSPENDED);
        college.setSuspendedAt(Instant.now());
        college.setSuspensionReason(request.suspensionReason().trim());
        College saved = collegeRepository.save(college);

        userRepository.incrementTokenVersionByCollegeId(saved.getId());

        DeanAppointment activeDean = deanAppointmentRepository.findFirstByCollegeIdAndActiveTrue(saved.getId()).orElse(null);
        return toCollegeDto(saved, activeDean);
    }

    @Transactional
    public CollegeDTO activateCollege(Long id) {
        College college = collegeRepository.findLockedById(id)
            .orElseThrow(() -> new ResourceNotFoundException("College not found"));
        if (college.getStatus() == College.Status.ACTIVE) {
            throw new ConflictException("College is already active");
        }
        college.setStatus(College.Status.ACTIVE);
        college.setSuspendedAt(null);
        college.setSuspensionReason(null);
        College saved = collegeRepository.save(college);

        DeanAppointment activeDean = deanAppointmentRepository.findFirstByCollegeIdAndActiveTrue(saved.getId()).orElse(null);
        return toCollegeDto(saved, activeDean);
    }

    @Transactional(readOnly = true)
    public List<DeanAppointmentDTO> listDeanAppointments(Long collegeId) {
        if (!collegeRepository.existsById(collegeId)) {
            throw new ResourceNotFoundException("College not found");
        }
        return deanAppointmentRepository.findByCollegeIdOrderByAppointedAtDesc(collegeId).stream()
            .map(this::toDeanAppointmentDto)
            .toList();
    }

    /**
     * DEC-18(a): Strictly 1 active DeanAppointment per College.
     * Revokes any active appointment (preserving historical row & incrementing outgoing Dean tokenVersion)
     * without inventing an outgoing-Dean role/accountStatus transition, then appoints the replacement Dean.
     */
    @Transactional
    public DeanAppointmentDTO appointOrTransferDean(Long collegeId, DeanTransferRequest request) {
        User globalAdmin = requireGlobalAdmin();
        College college = collegeRepository.findLockedById(collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("College not found"));
        if (college.getStatus() != College.Status.ACTIVE) {
            throw new ConflictException("Cannot appoint a Dean for a suspended college");
        }

        Instant now = Instant.now();
        List<DeanAppointment> activeAppointments = deanAppointmentRepository.findActiveByCollegeIdForUpdate(collegeId);
        for (DeanAppointment active : activeAppointments) {
            active.setActive(false);
            active.setRevokedBy(globalAdmin);
            active.setRevokedAt(now);
            deanAppointmentRepository.saveAndFlush(active);

            User outgoingDean = userRepository.findLockedById(active.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Outgoing Dean user not found"));
            outgoingDean.incrementTokenVersion();
            userRepository.saveAndFlush(outgoingDean);
        }

        User replacementDean = resolveReplacementDean(college, request);

        DeanAppointment next = new DeanAppointment();
        next.setCollege(college);
        next.setUser(replacementDean);
        next.setDesignation(request.designation() != null && !request.designation().isBlank()
            ? request.designation().trim()
            : "Dean");
        next.setActive(true);
        next.setAppointedBy(globalAdmin);
        next.setAppointedAt(now);

        DeanAppointment saved;
        try {
            saved = deanAppointmentRepository.saveAndFlush(next);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Active Dean appointment constraint violated", ex);
        }
        return toDeanAppointmentDto(saved);
    }

    @Transactional
    public void revokeActiveDean(Long collegeId) {
        User globalAdmin = requireGlobalAdmin();
        if (!collegeRepository.existsById(collegeId)) {
            throw new ResourceNotFoundException("College not found");
        }
        List<DeanAppointment> activeAppointments = deanAppointmentRepository.findActiveByCollegeIdForUpdate(collegeId);
        if (activeAppointments.isEmpty()) {
            throw new ResourceNotFoundException("No active Dean appointment found for this college");
        }
        Instant now = Instant.now();
        for (DeanAppointment active : activeAppointments) {
            active.setActive(false);
            active.setRevokedBy(globalAdmin);
            active.setRevokedAt(now);
            deanAppointmentRepository.saveAndFlush(active);

            User deanUser = userRepository.findLockedById(active.getUser().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Dean user not found"));
            deanUser.incrementTokenVersion();
            userRepository.saveAndFlush(deanUser);
        }
    }

    /**
     * GLOBAL_ADMIN-only Dean user status toggle.
     * Deactivating ends active DeanAppointment and increments tokenVersion atomically.
     * Reactivating restores accountStatus=ACTIVE only and NEVER silently restores a revoked DeanAppointment.
     */
    @Transactional
    public UserDTO updateDeanStatus(Long userId, UserStatusUpdateRequest request) {
        User globalAdmin = requireGlobalAdmin();
        User target = userRepository.findLockedById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (target.getRole() != User.Role.DEAN) {
            throw new BadRequestException("Target user is not a Dean");
        }

        boolean targetActive = Boolean.TRUE.equals(request.active());
        if (!targetActive) {
            Instant now = Instant.now();
            List<DeanAppointment> activeAppointments = deanAppointmentRepository.findActiveByUserIdForUpdate(target.getId());
            for (DeanAppointment active : activeAppointments) {
                active.setActive(false);
                active.setRevokedBy(globalAdmin);
                active.setRevokedAt(now);
                deanAppointmentRepository.saveAndFlush(active);
            }
            if (target.getAccountStatus() == User.AccountStatus.ACTIVE) {
                target.incrementTokenVersion();
            }
            target.setAccountStatus(User.AccountStatus.INACTIVE);
        } else {
            target.setAccountStatus(User.AccountStatus.ACTIVE);
        }
        return userMapper.toDto(userRepository.save(target), null);
    }

    @Transactional(readOnly = true)
    public List<UserDTO> listGlobalAdmins() {
        return userRepository.findByRole(User.Role.GLOBAL_ADMIN).stream()
            .map(u -> userMapper.toDto(u, null))
            .toList();
    }

    @Transactional
    public UserDTO updateGlobalAdminStatus(Long userId, UserStatusUpdateRequest request) {
        User currentAdmin = requireGlobalAdmin();
        boolean targetActive = Boolean.TRUE.equals(request.active());

        if (!targetActive) {
            if (currentAdmin.getId().equals(userId)) {
                throw new ConflictException("Cannot deactivate your own account");
            }
            // Acquire ordered pessimistic locks across all ACTIVE GLOBAL_ADMIN rows first
            // so concurrent deactivations never invert lock acquisition order.
            List<User> activeGlobalAdmins = userRepository.findByRoleAndAccountStatusForUpdate(
                User.Role.GLOBAL_ADMIN, User.AccountStatus.ACTIVE);
            User target = userRepository.findLockedById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            if (target.getRole() != User.Role.GLOBAL_ADMIN) {
                throw new BadRequestException("Target user is not a Global Admin");
            }
            boolean targetIsActive = activeGlobalAdmins.stream().anyMatch(a -> a.getId().equals(target.getId()));
            boolean hasOtherActive = activeGlobalAdmins.stream().anyMatch(a -> !a.getId().equals(target.getId()));
            if (targetIsActive && !hasOtherActive) {
                throw new ConflictException("Cannot deactivate the last active Global Admin");
            }
            if (target.getAccountStatus() == User.AccountStatus.ACTIVE) {
                target.incrementTokenVersion();
            }
            target.setAccountStatus(User.AccountStatus.INACTIVE);
            return userMapper.toDto(userRepository.save(target), null);
        } else {
            User target = userRepository.findLockedById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            if (target.getRole() != User.Role.GLOBAL_ADMIN) {
                throw new BadRequestException("Target user is not a Global Admin");
            }
            target.setAccountStatus(User.AccountStatus.ACTIVE);
            return userMapper.toDto(userRepository.save(target), null);
        }
    }

    private User resolveReplacementDean(College college, DeanTransferRequest request) {
        if (request.existingUserId() != null) {
            User candidate = userRepository.findLockedById(request.existingUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Replacement user not found"));
            if (candidate.getRole() == User.Role.GLOBAL_ADMIN || candidate.getCollege() == null
                || !candidate.getCollege().getId().equals(college.getId())) {
                throw new BadRequestException("Replacement user must belong to the target college");
            }
            if (candidate.getAccountStatus() != User.AccountStatus.ACTIVE) {
                throw new ConflictException("Replacement user account must be ACTIVE");
            }
            if (candidate.getRole() == User.Role.STUDENT) {
                if (submissionRepository.existsByStudentIdAndCollegeId(candidate.getId(), college.getId())) {
                    throw new ConflictException("Cannot promote student with existing submissions to Dean");
                }
                studentRepository.findByIdAndCollegeId(candidate.getId(), college.getId())
                    .ifPresent(studentRepository::delete);
            } else if (candidate.getRole() == User.Role.TEACHER) {
                if (sectionRepository.existsByTeacherIdAndCollegeId(candidate.getId(), college.getId())
                    || assignmentRepository.existsByTeacherIdAndCollegeId(candidate.getId(), college.getId())) {
                    throw new ConflictException("Cannot promote teacher with existing sections or assignments to Dean");
                }
                teacherRepository.findByIdAndCollegeId(candidate.getId(), college.getId())
                    .ifPresent(teacherRepository::delete);
            }
            candidate.setRole(User.Role.DEAN);
            candidate.incrementTokenVersion();
            return userRepository.saveAndFlush(candidate);
        }

        if (isBlank(request.fullName()) || isBlank(request.email()) || isBlank(request.password())) {
            throw new BadRequestException("Replacement Dean fullName, email, and password are required");
        }
        String normalizedEmail = EmailReservationService.normalizeEmail(request.email());
        User newDean = new User();
        newDean.setCollege(college);
        newDean.setFullName(request.fullName().trim());
        newDean.setEmail(normalizedEmail);
        newDean.setPassword(passwordEncoder.encode(request.password()));
        newDean.setRole(User.Role.DEAN);
        newDean.setAccountStatus(User.AccountStatus.ACTIVE);
        newDean.setTokenVersion(0);
        User saved;
        try {
            saved = userRepository.saveAndFlush(newDean);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email is already registered", ex);
        }
        emailReservationService.claimForUser(normalizedEmail, saved.getId(), EmailReservation.Status.ACTIVE_USER);
        return saved;
    }

    private User requireGlobalAdmin() {
        User user = currentUserService.getCurrentUser();
        if (user.getRole() != User.Role.GLOBAL_ADMIN || user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new BadRequestException("Global Admin authority required");
        }
        return user;
    }

    private CollegeRegistrationRequest.Status parseRequestStatus(String status) {
        try {
            return CollegeRegistrationRequest.Status.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid request status: " + status);
        }
    }

    private College.Status parseCollegeStatus(String status) {
        try {
            return College.Status.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid college status: " + status);
        }
    }

    private boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    private CollegeRegistrationRequestDTO toRequestDto(CollegeRegistrationRequest req) {
        return new CollegeRegistrationRequestDTO(
            req.getId(),
            req.getCollegeName(),
            req.getCollegeCode(),
            req.getOfficialEmail(),
            req.getWebsiteUrl(),
            req.getAddress(),
            req.getApplicantName(),
            req.getApplicantEmail(),
            req.getApplicantDesignation(),
            req.getApplicantPhone(),
            req.getStatus().name(),
            req.getRejectionReason(),
            req.getReviewedBy() != null ? req.getReviewedBy().getId() : null,
            req.getReviewedAt(),
            req.getApprovedCollege() != null ? req.getApprovedCollege().getId() : null,
            req.getExpiresAt(),
            req.getCreatedAt()
        );
    }

    private CollegeDTO toCollegeDto(College college, DeanAppointment activeDean) {
        return new CollegeDTO(
            college.getId(),
            college.getName(),
            college.getCode(),
            college.getOfficialEmail(),
            college.getWebsiteUrl(),
            college.getAddress(),
            college.getStatus().name(),
            college.getApprovedBy() != null ? college.getApprovedBy().getId() : null,
            college.getApprovedAt(),
            college.getSuspendedAt(),
            college.getSuspensionReason(),
            activeDean != null ? toDeanAppointmentDto(activeDean) : null,
            college.getCreatedAt(),
            college.getUpdatedAt()
        );
    }

    private DeanAppointmentDTO toDeanAppointmentDto(DeanAppointment da) {
        return new DeanAppointmentDTO(
            da.getId(),
            da.getCollege() != null ? da.getCollege().getId() : null,
            da.getUser() != null ? da.getUser().getId() : null,
            da.getUser() != null ? da.getUser().getFullName() : null,
            da.getUser() != null ? da.getUser().getEmail() : null,
            da.getDesignation(),
            da.isActive(),
            da.getAppointedBy() != null ? da.getAppointedBy().getId() : null,
            da.getAppointedAt(),
            da.getRevokedBy() != null ? da.getRevokedBy().getId() : null,
            da.getRevokedAt()
        );
    }
}
