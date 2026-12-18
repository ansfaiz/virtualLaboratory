package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.dean.ApproveRegistrationRequest;
import com.virtualLaboratory.dto.dean.RejectRegistrationRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.notifications.NotificationEvent;
import com.virtualLaboratory.notifications.NotificationPort;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.NotificationRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Locale;

@Service
public class DeanRegistrationService {
    private static final List<User.Role> REGISTRATION_ROLES = List.of(User.Role.TEACHER, User.Role.STUDENT);

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final BatchRepository batchRepository;
    private final SubmissionRepository submissionRepository;
    private final SectionRepository sectionRepository;
    private final AssignmentRepository assignmentRepository;
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRequestRepository collegeRegistrationRequestRepository;
    private final NotificationRepository notificationRepository;
    private final EmailReservationService emailReservationService;
    private final CurrentUserService currentUserService;
    private final UserService userService;
    private final NotificationPort notificationPort;

    public DeanRegistrationService(UserRepository userRepository,
                                   StudentRepository studentRepository,
                                   TeacherRepository teacherRepository,
                                   BatchRepository batchRepository,
                                   SubmissionRepository submissionRepository,
                                   SectionRepository sectionRepository,
                                   AssignmentRepository assignmentRepository,
                                   CoordinatorAppointmentRepository coordinatorAppointmentRepository,
                                   DeanAppointmentRepository deanAppointmentRepository,
                                   CollegeRepository collegeRepository,
                                   CollegeRegistrationRequestRepository collegeRegistrationRequestRepository,
                                   NotificationRepository notificationRepository,
                                   EmailReservationService emailReservationService,
                                   CurrentUserService currentUserService,
                                   UserService userService,
                                   NotificationPort notificationPort) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.batchRepository = batchRepository;
        this.submissionRepository = submissionRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.collegeRepository = collegeRepository;
        this.collegeRegistrationRequestRepository = collegeRegistrationRequestRepository;
        this.notificationRepository = notificationRepository;
        this.emailReservationService = emailReservationService;
        this.currentUserService = currentUserService;
        this.userService = userService;
        this.notificationPort = notificationPort;
    }

    @Transactional(readOnly = true)
    public Page<UserDTO> listRegistrations(
            String status,
            String role,
            Long departmentId,
            String q,
            Pageable pageable) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User.AccountStatus parsedStatus = parseStatus(status);
        List<User.Role> roles = parseRoleFilter(role);
        String search = q != null && !q.isBlank() ? q.trim() : null;

        Page<User> page = userRepository.searchRegistrations(
            collegeId, roles, parsedStatus, departmentId, search, pageable);
        return userService.mapUsersPage(page, collegeId);
    }

    @Transactional
    public UserDTO approveRegistration(Long userId, ApproveRegistrationRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Long collegeId = college.getId();
        User dean = currentUserService.getCurrentUser();

        User target = userRepository.findLockedByIdAndCollegeId(userId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Registration user not found"));
        assertRegistrationRole(target);

        if (target.getAccountStatus() != User.AccountStatus.PENDING_APPROVAL
            && target.getAccountStatus() != User.AccountStatus.REJECTED) {
            throw new ConflictException("Only pending or rejected registrations can be approved");
        }

        String approvedBatchSummary = null;
        if (target.getRole() == User.Role.STUDENT) {
            Batch batch = resolveBatchForStudentApproval(college, request);
            Student student = studentRepository.findLockedByIdAndCollegeId(target.getId(), collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Student profile not found"));
            student.setBatch(batch);
            studentRepository.saveAndFlush(student);
            approvedBatchSummary = batch.getName() + " (" + batch.getYear() + ")";
        } else {
            if (request != null && (request.existingBatchId() != null || request.createBatch() != null)) {
                throw new BadRequestException("Teachers cannot be assigned directly to a batch during approval");
            }
        }

        Instant reviewedAt = Instant.now();
        target.setAccountStatus(User.AccountStatus.ACTIVE);
        target.setRejectionReason(null);
        target.setReviewedBy(dean);
        target.setReviewedAt(reviewedAt);
        User saved = userRepository.saveAndFlush(target);

        emailReservationService.ensureUserReservationIdempotent(
            saved.getEmail(),
            saved.getId(),
            EmailReservation.Status.ACTIVE_USER
        );

        String message = saved.getRole() == User.Role.STUDENT
            ? "Your student registration for " + college.getName() + " has been approved (Batch: " + approvedBatchSummary + ")."
            : "Your teacher registration for " + college.getName() + " has been approved.";
        notificationPort.publish(new NotificationEvent(
            collegeId,
            saved.getId(),
            NotificationEvent.USER_REGISTRATION_APPROVED,
            "Registration Approved",
            message,
            saved.getRole() == User.Role.STUDENT ? "/student" : "/teacher",
            "user-reg-approved:" + saved.getId() + ":" + reviewedAt.toEpochMilli()
        ));

        return userService.toDto(saved);
    }

    @Transactional
    public UserDTO rejectRegistration(Long userId, RejectRegistrationRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User dean = currentUserService.getCurrentUser();

        User target = userRepository.findLockedByIdAndCollegeId(userId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Registration user not found"));
        assertRegistrationRole(target);

        if (target.getAccountStatus() != User.AccountStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only pending registration requests can be rejected");
        }

        String trimmedReason = request != null && request.reason() != null ? request.reason().trim() : "";
        if (trimmedReason.isEmpty()) {
            throw new BadRequestException("Rejection reason is required");
        }

        Instant reviewedAt = Instant.now();
        target.setAccountStatus(User.AccountStatus.REJECTED);
        target.setRejectionReason(trimmedReason);
        target.setReviewedBy(dean);
        target.setReviewedAt(reviewedAt);
        target.incrementTokenVersion();
        User saved = userRepository.saveAndFlush(target);

        emailReservationService.ensureUserReservationIdempotent(
            saved.getEmail(),
            saved.getId(),
            EmailReservation.Status.REJECTED_USER
        );

        notificationPort.publish(new NotificationEvent(
            collegeId,
            saved.getId(),
            NotificationEvent.USER_REGISTRATION_REJECTED,
            "Registration Rejected",
            "Your registration request was rejected: " + trimmedReason,
            "/login",
            "user-reg-rejected:" + saved.getId() + ":" + reviewedAt.toEpochMilli()
        ));

        return userService.toDto(saved);
    }

    @Transactional
    public void purgeRejectedStub(Long userId) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User target = userRepository.findLockedByIdAndCollegeId(userId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Registration user not found"));
        assertRegistrationRole(target);

        if (target.getAccountStatus() != User.AccountStatus.REJECTED) {
            throw new ConflictException("Only rejected registration stubs can be purged");
        }

        if (hasAnyHistory(target.getId(), collegeId)) {
            throw new ConflictException(
                "Cannot purge rejected user because academic or governance history exists");
        }

        purgeZeroHistoryUser(target, collegeId);
    }

    @Transactional
    public boolean purgeExpiredRejectedStubIfZeroHistory(Long userId) {
        User target = userRepository.findLockedById(userId).orElse(null);
        if (target == null
            || target.getAccountStatus() != User.AccountStatus.REJECTED
            || (target.getRole() != User.Role.STUDENT && target.getRole() != User.Role.TEACHER)
            || target.getCollege() == null) {
            return false;
        }
        Long collegeId = target.getCollege().getId();
        if (hasAnyHistory(target.getId(), collegeId)) {
            return false;
        }
        purgeZeroHistoryUser(target, collegeId);
        return true;
    }

    private void purgeZeroHistoryUser(User target, Long collegeId) {
        Long userId = target.getId();
        notificationRepository.deleteByRecipientUserId(userId);
        studentRepository.findByIdAndCollegeId(userId, collegeId).ifPresent(studentRepository::delete);
        teacherRepository.findByIdAndCollegeId(userId, collegeId).ifPresent(teacherRepository::delete);
        emailReservationService.releaseUserReservation(target.getEmail(), userId);
        userRepository.delete(target);
    }

    private boolean hasAnyHistory(Long userId, Long collegeId) {
        return submissionRepository.existsByStudentIdAndCollegeId(userId, collegeId)
            || sectionRepository.existsByTeacherIdAndCollegeId(userId, collegeId)
            || assignmentRepository.existsByTeacherIdAndCollegeId(userId, collegeId)
            || coordinatorAppointmentRepository.existsByTeacherIdAndCollegeId(userId, collegeId)
            || coordinatorAppointmentRepository.existsByAppointedByIdOrRevokedById(userId, userId)
            || deanAppointmentRepository.existsByUserId(userId)
            || deanAppointmentRepository.existsByAppointedByIdOrRevokedById(userId, userId)
            || userRepository.existsByReviewedById(userId)
            || collegeRepository.existsByApprovedById(userId)
            || collegeRegistrationRequestRepository.existsByReviewedById(userId);
    }

    private Batch resolveBatchForStudentApproval(College college, ApproveRegistrationRequest request) {
        if (request == null || (request.existingBatchId() == null && request.createBatch() == null)) {
            throw new BadRequestException("Student approval requires either an existing batch or a new batch");
        }
        if (request.existingBatchId() != null && request.createBatch() != null) {
            throw new BadRequestException("Provide either existingBatchId or createBatch, not both");
        }
        if (request.existingBatchId() != null) {
            return batchRepository.findLockedByIdAndCollegeId(request.existingBatchId(), college.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Selected batch was not found in this college"));
        }

        ApproveRegistrationRequest.CreateBatchPayload payload = request.createBatch();
        String trimmedName = payload.name().trim();
        if (batchRepository.existsByCollegeIdAndNameIgnoreCaseAndYear(college.getId(), trimmedName, payload.year())) {
            throw new ConflictException("Batch with the same name and year already exists in this college");
        }
        Batch batch = new Batch();
        batch.setCollege(college);
        batch.setName(trimmedName);
        batch.setYear(payload.year());
        batch.setStartDate(payload.startDate());
        try {
            return batchRepository.saveAndFlush(batch);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Batch with the same name and year already exists in this college", ex);
        }
    }

    private static void assertRegistrationRole(User target) {
        if (target.getRole() != User.Role.STUDENT && target.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Dean cannot review Dean or Global Admin accounts");
        }
    }

    private static User.AccountStatus parseStatus(String status) {
        if (status == null || status.isBlank() || "ALL".equalsIgnoreCase(status.trim())) {
            return null;
        }
        try {
            return User.AccountStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid account status filter: " + status);
        }
    }

    private static List<User.Role> parseRoleFilter(String role) {
        if (role == null || role.isBlank() || "ALL".equalsIgnoreCase(role.trim())) {
            return REGISTRATION_ROLES;
        }
        try {
            User.Role parsed = User.Role.valueOf(role.trim().toUpperCase(Locale.ROOT));
            if (parsed != User.Role.STUDENT && parsed != User.Role.TEACHER) {
                throw new BadRequestException("Role filter must be STUDENT or TEACHER");
            }
            return List.of(parsed);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Invalid role filter: " + role);
        }
    }
}
