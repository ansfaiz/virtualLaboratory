package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.user.PasswordChangeRequest;
import com.virtualLaboratory.dto.user.PasswordResetRequest;
import com.virtualLaboratory.dto.user.SelfProfileUpdateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.dto.user.UserUpdateRequest;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final SubmissionRepository submissionRepository;
    private final SectionRepository sectionRepository;
    private final AssignmentRepository assignmentRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRequestRepository collegeRegistrationRequestRepository;
    private final CurrentUserService currentUserService;
    private final EmailReservationService emailReservationService;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository,
                       StudentRepository studentRepository,
                       TeacherRepository teacherRepository,
                       SubmissionRepository submissionRepository,
                       SectionRepository sectionRepository,
                       AssignmentRepository assignmentRepository,
                       DeanAppointmentRepository deanAppointmentRepository,
                       CollegeRepository collegeRepository,
                       CollegeRegistrationRequestRepository collegeRegistrationRequestRepository,
                       CurrentUserService currentUserService,
                       EmailReservationService emailReservationService,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.submissionRepository = submissionRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.collegeRepository = collegeRepository;
        this.collegeRegistrationRequestRepository = collegeRegistrationRequestRepository;
        this.currentUserService = currentUserService;
        this.emailReservationService = emailReservationService;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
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

        List<Long> userIds = usersPage.getContent().stream().map(User::getId).toList();
        Map<Long, Long> batchByUserId = userIds.isEmpty()
            ? Map.of()
            : studentRepository.findByIdInAndCollegeId(userIds, collegeId).stream()
                .filter(s -> s.getBatch() != null)
                .collect(Collectors.toMap(Student::getId, s -> s.getBatch().getId()));

        return usersPage.map(u -> userMapper.toDto(u, batchByUserId.get(u.getId())));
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
            || deanAppointmentRepository.existsByUserId(id)
            || deanAppointmentRepository.existsByAppointedByIdOrRevokedById(id, id)
            || collegeRepository.existsByApprovedById(id)
            || collegeRegistrationRequestRepository.existsByReviewedById(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot delete user with dependent academic or historical records; deactivate the user instead");
        }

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
        return userMapper.toDto(user, getBatchId(user));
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
