package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.user.PasswordChangeRequest;
import com.virtualLaboratory.dto.user.PasswordResetRequest;
import com.virtualLaboratory.dto.user.RegistrationResponse;
import com.virtualLaboratory.dto.user.SelfProfileUpdateRequest;
import com.virtualLaboratory.dto.user.UserCreateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.dto.user.UserUpdateRequest;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CoordinatorAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.notifications.NotificationEvent;
import com.virtualLaboratory.notifications.NotificationPort;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SubmissionRepository submissionRepository;
    private final SectionRepository sectionRepository;
    private final AssignmentRepository assignmentRepository;
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final CollegeRepository collegeRepository;
    private final DepartmentRepository departmentRepository;
    private final CollegeRegistrationRequestRepository collegeRegistrationRequestRepository;
    private final NotificationRepository notificationRepository;
    private final CurrentUserService currentUserService;
    private final EmailReservationService emailReservationService;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final NotificationPort notificationPort;

    public UserService(UserRepository userRepository,
                       StudentRepository studentRepository,
                       TeacherRepository teacherRepository,
                       SubmissionRepository submissionRepository,
                       SectionRepository sectionRepository,
                       AssignmentRepository assignmentRepository,
                       CoordinatorAppointmentRepository coordinatorAppointmentRepository,
                       DeanAppointmentRepository deanAppointmentRepository,
                       CollegeRepository collegeRepository,
                       DepartmentRepository departmentRepository,
                       CollegeRegistrationRequestRepository collegeRegistrationRequestRepository,
                       NotificationRepository notificationRepository,
                       CurrentUserService currentUserService,
                       EmailReservationService emailReservationService,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper,
                       NotificationPort notificationPort) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.submissionRepository = submissionRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.collegeRepository = collegeRepository;
        this.departmentRepository = departmentRepository;
        this.collegeRegistrationRequestRepository = collegeRegistrationRequestRepository;
        this.notificationRepository = notificationRepository;
        this.currentUserService = currentUserService;
        this.emailReservationService = emailReservationService;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
        this.notificationPort = notificationPort;
    }

    /**
     * Public self-registration for STUDENT and TEACHER accounts under an ACTIVE college
     * and active department. Creates PENDING_APPROVAL users without issuing JWTs.
     */
    @Transactional
    public RegistrationResponse registerPublicUser(UserCreateRequest request) {
        String normalizedEmail = EmailReservationService.normalizeEmail(request.email());
        if (normalizedEmail == null || normalizedEmail.isEmpty()) {
            throw new BadRequestException("Valid email is required");
        }

        User.Role targetRole = parsePublicAccountType(request.accountType());
        College college = collegeRepository.findById(request.collegeId())
            .orElseThrow(() -> new ResourceNotFoundException("Selected college was not found"));
        if (college.getStatus() != College.Status.ACTIVE) {
            throw new BadRequestException("Selected college is not accepting registrations");
        }

        Department department = departmentRepository.findByIdAndCollegeId(request.departmentId(), college.getId())
            .orElseThrow(() -> new BadRequestException("Selected department does not belong to the chosen college"));
        if (!department.isActive()) {
            throw new BadRequestException("Selected department is currently inactive");
        }

        String rollNumber = null;
        String employeeId = null;
        String designation = trimToNull(request.designation());
        if (targetRole == User.Role.STUDENT) {
            rollNumber = trimToNull(request.rollNumber());
            if (rollNumber == null) {
                throw new BadRequestException("Roll number is required for student registration");
            }
            if (studentRepository.existsByCollegeIdAndRollNumberIgnoreCase(college.getId(), rollNumber)) {
                throw new ConflictException("Roll number is already registered in this college");
            }
        } else {
            employeeId = trimToNull(request.employeeId());
            if (employeeId == null) {
                throw new BadRequestException("Employee ID is required for teacher registration");
            }
            if (teacherRepository.existsByCollegeIdAndEmployeeIdIgnoreCase(college.getId(), employeeId)) {
                throw new ConflictException("Employee ID is already registered in this college");
            }
        }

        User user = new User();
        user.setCollege(college);
        user.setFullName(request.name().trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(targetRole);
        user.setAccountStatus(User.AccountStatus.PENDING_APPROVAL);
        user.setTokenVersion(0);

        User savedUser;
        try {
            savedUser = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Email is already registered or reserved", ex);
        }

        emailReservationService.claimForUser(
            normalizedEmail,
            savedUser.getId(),
            EmailReservation.Status.PENDING_REQUEST
        );

        if (targetRole == User.Role.STUDENT) {
            Student student = new Student();
            student.setUser(savedUser);
            student.setCollege(college);
            student.setDepartment(department);
            student.setRollNumber(rollNumber);
            student.setBatch(null);
            student.setSection(null);
            try {
                studentRepository.saveAndFlush(student);
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("Roll number is already registered in this college", ex);
            }
        } else {
            Teacher teacher = new Teacher();
            teacher.setUser(savedUser);
            teacher.setCollege(college);
            teacher.setDepartment(department);
            teacher.setEmployeeId(employeeId);
            teacher.setDesignation(designation);
            try {
                teacherRepository.saveAndFlush(teacher);
            } catch (DataIntegrityViolationException ex) {
                throw new ConflictException("Employee ID is already registered in this college", ex);
            }
        }

        deanAppointmentRepository.findFirstByCollegeIdAndActiveTrue(college.getId()).ifPresent(deanApp ->
            notificationPort.publish(new NotificationEvent(
                college.getId(),
                deanApp.getUser().getId(),
                NotificationEvent.USER_REGISTRATION_SUBMITTED,
                "New " + (targetRole == User.Role.STUDENT ? "Student" : "Teacher") + " Registration",
                savedUser.getFullName() + " (" + department.getCode() + ") submitted a registration request.",
                "/dean/registrations",
                "user-reg-submitted:" + savedUser.getId() + ":dean:" + deanApp.getUser().getId()
            ))
        );

        return new RegistrationResponse(
            savedUser.getId(),
            savedUser.getEmail(),
            savedUser.getRole().name(),
            savedUser.getAccountStatus().name(),
            college.getId(),
            department.getId()
        );
    }

    /**
     * DEAN-only: college-scoped user directory.
     */
    @Transactional(readOnly = true)
    public Page<UserDTO> getUsers(String role, Long batchId, Pageable pageable) {
        Long collegeId = currentUserService.requireCurrentCollegeId();

        User.Role desiredRole = null;
        if (role != null && !role.isBlank()) {
            desiredRole = parseRole(role);
            if (desiredRole == User.Role.GLOBAL_ADMIN) {
                return Page.empty(pageable);
            }
        }

        Page<User> usersPage;
        if (batchId != null) {
            if (desiredRole != null && desiredRole != User.Role.STUDENT) {
                return Page.empty(pageable);
            }
            usersPage = userRepository.findByCollegeIdAndBatchIdAndOptionalRole(collegeId, batchId, desiredRole, pageable);
        } else if (desiredRole != null) {
            usersPage = userRepository.findByCollegeIdAndRole(collegeId, desiredRole, pageable);
        } else {
            usersPage = userRepository.findByCollegeId(collegeId, pageable);
        }

        return mapUsersPage(usersPage, collegeId);
    }

    @Transactional(readOnly = true)
    public Page<UserDTO> mapUsersPage(Page<User> usersPage, Long collegeId) {
        List<Long> userIds = usersPage.getContent().stream().map(User::getId).toList();
        if (userIds.isEmpty()) {
            return usersPage.map(u -> mapWithProfiles(u, null, null, List.of(), true));
        }

        Map<Long, Student> studentsById = studentRepository.findWithDetailsByIdInAndCollegeId(userIds, collegeId).stream()
            .collect(Collectors.toMap(Student::getId, Function.identity()));
        Map<Long, Teacher> teachersById = teacherRepository.findWithDepartmentByIdInAndCollegeId(userIds, collegeId).stream()
            .collect(Collectors.toMap(Teacher::getId, Function.identity()));

        Map<Long, List<Long>> coordBatchesByTeacherId = new HashMap<>();
        if (!teachersById.isEmpty()) {
            for (Object[] row : coordinatorAppointmentRepository
                    .findActiveBatchIdsByTeacherIdsAndCollegeId(collegeId, teachersById.keySet())) {
                Long teacherId = (Long) row[0];
                Long coordBatchId = (Long) row[1];
                coordBatchesByTeacherId.computeIfAbsent(teacherId, k -> new ArrayList<>()).add(coordBatchId);
            }
        }

        return usersPage.map(u -> mapWithProfiles(
            u,
            studentsById.get(u.getId()),
            teachersById.get(u.getId()),
            coordBatchesByTeacherId.getOrDefault(u.getId(), List.of()),
            true
        ));
    }

    /**
     * DEAN may retrieve any user in their own college (404 on cross-college IDs).
     * Any other authenticated user may only retrieve their own profile.
     */
    @Transactional(readOnly = true)
    public UserDTO getUserById(Long id) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.DEAN) {
            Long collegeId = currentUserService.requireCurrentCollegeId();
            User target = userRepository.findByIdAndCollegeId(id, collegeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
            return toDto(target);
        }
        if (!currentUser.getId().equals(id)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        return toDto(currentUser);
    }

    /**
     * DEAN-only: update TEACHER or STUDENT name/email within own college.
     * Role switching and Batch allocation are disallowed in Stage 2.
     */
    @Transactional
    public UserDTO updateUser(Long id, UserUpdateRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User target = userRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        assertManageableCollegeUser(target, "Dean cannot modify another Dean or Global Admin account");

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must not be blank");
            }
            target.setFullName(trimmedName);
        }

        if (request.email() != null) {
            String normalized = EmailReservationService.normalizeEmail(request.email());
            if (normalized == null || normalized.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email must not be blank");
            }
            if (!normalized.equals(EmailReservationService.normalizeEmail(target.getEmail()))) {
                emailReservationService.swapUserEmail(target, normalized);
            }
        }

        return toDto(userRepository.save(target));
    }

    /**
     * DEAN-only: toggle ACTIVE <-> INACTIVE for TEACHER/STUDENT accounts in own college.
     * Modifying another DEAN or GLOBAL_ADMIN is forbidden (403).
     */
    @Transactional
    public UserDTO updateUserStatus(Long id, UserStatusUpdateRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User target = userRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        assertManageableCollegeUser(target, "Dean cannot change status of a Dean or Global Admin account");

        if (target.getAccountStatus() == User.AccountStatus.PENDING_APPROVAL
            || target.getAccountStatus() == User.AccountStatus.REJECTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Pending or rejected registration accounts are managed via Stage 3 approval workflow");
        }

        boolean targetActive = Boolean.TRUE.equals(request.active());
        if (!targetActive && target.getAccountStatus() == User.AccountStatus.ACTIVE) {
            target.incrementTokenVersion();
            if (target.getRole() == User.Role.TEACHER) {
                User dean = currentUserService.getCurrentUser();
                Instant now = Instant.now();
                List<CoordinatorAppointment> activeAppointments = coordinatorAppointmentRepository
                    .findActiveByTeacherIdAndCollegeIdForUpdate(target.getId(), collegeId);
                for (CoordinatorAppointment appointment : activeAppointments) {
                    appointment.setActive(false);
                    appointment.setRevokedBy(dean);
                    appointment.setRevokedAt(now);
                    appointment.setRevokeReason("Teacher account deactivated");
                }
                if (!activeAppointments.isEmpty()) {
                    coordinatorAppointmentRepository.saveAll(activeAppointments);
                }
            }
        }
        target.setAccountStatus(targetActive ? User.AccountStatus.ACTIVE : User.AccountStatus.INACTIVE);
        return toDto(userRepository.save(target));
    }

    /**
     * Any authenticated user: update own name and email (atomic 3-step EmailReservation swap).
     */
    @Transactional
    public UserDTO updateMyProfile(SelfProfileUpdateRequest request) {
        User current = currentUserService.getCurrentUser();
        User locked = userRepository.findLockedById(current.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must not be blank");
            }
            locked.setFullName(trimmedName);
        }

        if (request.email() != null) {
            String normalized = EmailReservationService.normalizeEmail(request.email());
            if (normalized == null || normalized.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email must not be blank");
            }
            if (!normalized.equals(EmailReservationService.normalizeEmail(locked.getEmail()))) {
                emailReservationService.swapUserEmail(locked, normalized);
            }
        }

        return toDto(userRepository.save(locked));
    }

    /**
     * DEAN-only: hard-delete a zero-history TEACHER/STUDENT in own college.
     * Protected by ON DELETE RESTRICT checks; historical appointments/records return 409.
     */
    @Transactional
    public void deleteUser(Long id) {
        User currentUser = currentUserService.getCurrentUser();
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User target = userRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (currentUser.getId().equals(target.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete your own account");
        }
        assertManageableCollegeUser(target, "Dean cannot delete a Dean or Global Admin account");

        if (submissionRepository.existsByStudentIdAndCollegeId(id, collegeId)
            || sectionRepository.existsByTeacherIdAndCollegeId(id, collegeId)
            || assignmentRepository.existsByTeacherIdAndCollegeId(id, collegeId)
            || coordinatorAppointmentRepository.existsByTeacherIdAndCollegeId(id, collegeId)
            || coordinatorAppointmentRepository.existsByAppointedByIdOrRevokedById(id, id)
            || deanAppointmentRepository.existsByUserId(id)
            || deanAppointmentRepository.existsByAppointedByIdOrRevokedById(id, id)
            || userRepository.existsByReviewedById(id)
            || collegeRepository.existsByApprovedById(id)
            || collegeRegistrationRequestRepository.existsByReviewedById(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot delete user with dependent academic or historical records; deactivate the user instead");
        }

        notificationRepository.deleteByRecipientUserId(id);
        studentRepository.findByIdAndCollegeId(id, collegeId).ifPresent(studentRepository::delete);
        teacherRepository.findByIdAndCollegeId(id, collegeId).ifPresent(teacherRepository::delete);
        emailReservationService.releaseUserReservation(target.getEmail(), target.getId());
        userRepository.delete(target);
    }

    /**
     * DEAN-only: reset password for TEACHER/STUDENT in own college.
     */
    @Transactional
    public void resetPassword(Long id, PasswordResetRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User target = userRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        assertManageableCollegeUser(target, "Dean cannot reset password for a Dean or Global Admin account");

        target.setPassword(passwordEncoder.encode(request.newPassword()));
        target.incrementTokenVersion();
        userRepository.save(target);
    }

    /**
     * Any authenticated user: change own password with current password check.
     */
    @Transactional
    public void changeMyPassword(PasswordChangeRequest request) {
        User current = currentUserService.getCurrentUser();
        User locked = userRepository.findLockedById(current.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        if (!passwordEncoder.matches(request.currentPassword(), locked.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        locked.setPassword(passwordEncoder.encode(request.newPassword()));
        locked.incrementTokenVersion();
        userRepository.save(locked);
    }

    @Transactional(readOnly = true)
    public UserDTO toDto(User user) {
        if (user == null) {
            return null;
        }
        Long collegeId = user.getCollege() != null ? user.getCollege().getId() : null;
        Student student = collegeId != null && user.getRole() == User.Role.STUDENT
            ? studentRepository.findWithDetailsByIdAndCollegeId(user.getId(), collegeId).orElse(null)
            : null;
        Teacher teacher = collegeId != null && user.getRole() == User.Role.TEACHER
            ? teacherRepository.findWithDepartmentByIdAndCollegeId(user.getId(), collegeId).orElse(null)
            : null;
        List<Long> coordinatorBatchIds = (collegeId != null && user.getRole() == User.Role.TEACHER)
            ? coordinatorAppointmentRepository.findActiveBatchIdsByTeacherIdAndCollegeId(user.getId(), collegeId)
            : List.of();
        return mapWithProfiles(user, student, teacher, coordinatorBatchIds, true);
    }

    @Transactional(readOnly = true)
    public Long getBatchId(User user) {
        if (user == null || user.getCollege() == null) {
            return null;
        }
        return studentRepository.findByIdAndCollegeId(user.getId(), user.getCollege().getId())
            .map(student -> student.getBatch() != null ? student.getBatch().getId() : null)
            .orElse(null);
    }

    private UserDTO mapWithProfiles(
            User user,
            Student student,
            Teacher teacher,
            List<Long> coordinatorBatchIds,
            boolean includeReviewMetadata) {
        Long batchId = student != null && student.getBatch() != null ? student.getBatch().getId() : null;
        Long departmentId = null;
        String departmentName = null;
        String rollNumber = null;
        String employeeId = null;
        String designation = null;

        if (student != null) {
            rollNumber = student.getRollNumber();
            if (student.getDepartment() != null) {
                departmentId = student.getDepartment().getId();
                departmentName = student.getDepartment().getName();
            }
        } else if (teacher != null) {
            employeeId = teacher.getEmployeeId();
            designation = teacher.getDesignation();
            if (teacher.getDepartment() != null) {
                departmentId = teacher.getDepartment().getId();
                departmentName = teacher.getDepartment().getName();
            }
        }

        return userMapper.toDto(
            user,
            batchId,
            coordinatorBatchIds,
            departmentId,
            departmentName,
            rollNumber,
            employeeId,
            designation,
            includeReviewMetadata
        );
    }

    private User.Role parsePublicAccountType(String accountType) {
        if (accountType == null || accountType.isBlank()) {
            throw new BadRequestException("Account type must be STUDENT or TEACHER");
        }
        try {
            User.Role role = User.Role.valueOf(accountType.trim().toUpperCase(Locale.ROOT));
            if (role != User.Role.STUDENT && role != User.Role.TEACHER) {
                throw new BadRequestException("Public registration is permitted only for STUDENT or TEACHER accounts");
            }
            return role;
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Account type must be STUDENT or TEACHER");
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private void assertManageableCollegeUser(User target, String message) {
        if (target.getRole() == User.Role.DEAN || target.getRole() == User.Role.GLOBAL_ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, message);
        }
    }

    private User.Role parseRole(String role) {
        try {
            return User.Role.valueOf(role.trim());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role: " + role);
        }
    }
}
