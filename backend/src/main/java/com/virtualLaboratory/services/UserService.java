package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.user.AdminUserCreateRequest;
import com.virtualLaboratory.dto.user.PasswordChangeRequest;
import com.virtualLaboratory.dto.user.PasswordResetRequest;
import com.virtualLaboratory.dto.user.SelfProfileUpdateRequest;
import com.virtualLaboratory.dto.user.UserCreateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.dto.user.UserUpdateRequest;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.AdminRepository;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

@Service
public class UserService {
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final AdminRepository adminRepository;
    private final BatchRepository batchRepository;
    private final SubmissionRepository submissionRepository;
    private final SectionRepository sectionRepository;
    private final AssignmentRepository assignmentRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(UserRepository userRepository,
                       StudentRepository studentRepository,
                       TeacherRepository teacherRepository,
                       AdminRepository adminRepository,
                       BatchRepository batchRepository,
                       SubmissionRepository submissionRepository,
                       SectionRepository sectionRepository,
                       AssignmentRepository assignmentRepository,
                       PasswordEncoder passwordEncoder,
                       UserMapper userMapper) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.adminRepository = adminRepository;
        this.batchRepository = batchRepository;
        this.submissionRepository = submissionRepository;
        this.sectionRepository = sectionRepository;
        this.assignmentRepository = assignmentRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    /**
     * Public registration always creates a STUDENT.
     * The role field supplied by the caller is completely ignored.
     */
    @Transactional
    public UserDTO createUser(UserCreateRequest request) {
        // Duplicate email check — produce a 409 instead of letting the DB constraint fail silently
        if (userRepository.findByEmail(request.email()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        // Always STUDENT — do not read role from request
        User.Role role = User.Role.STUDENT;
        User user = userMapper.toEntity(request, passwordEncoder.encode(request.password()), role);
        User saved = userRepository.save(user);

        // Create Student profile row (public signup cannot self-assign a batch)
        Student student = new Student();
        student.setUser(saved);
        student.setBatch(null);
        studentRepository.save(student);

        return toDto(saved);
    }

    /**
     * ADMIN-only: create an ADMIN, TEACHER, or STUDENT user account.
     */
    @Transactional
    public UserDTO createUserByAdmin(AdminUserCreateRequest request) {
        User.Role role = parseRole(request.role());
        if (role == User.Role.Deen || role == User.Role.Coordinator) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Role Deen and Coordinator are not assignable via this API");
        }
        if (userRepository.findByEmail(request.email()) != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }

        User user = new User();
        user.setFullName(request.name());
        user.setEmail(request.email());
        user.setUsername(request.email());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role);
        user.setActive(true);
        user.setTokenVersion(0);
        User saved = userRepository.save(user);

        if (role == User.Role.STUDENT) {
            Student student = new Student();
            student.setUser(saved);
            if (request.batchId() != null) {
                Batch batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));
                student.setBatch(batch);
            }
            studentRepository.save(student);
        } else if (role == User.Role.TEACHER) {
            Teacher teacher = new Teacher();
            teacher.setUser(saved);
            teacherRepository.save(teacher);
        }

        return toDto(saved);
    }

    /**
     * ADMIN-only endpoint: list all users with database-level filtering, sorting, and pagination.
     */
    public Page<UserDTO> getUsers(String role, Long batchId, Pageable pageable) {
        User.Role desiredRole = null;
        if (role != null && !role.isBlank()) {
            desiredRole = parseRole(role);
        }

        Page<User> usersPage;
        if (batchId != null) {
            if (desiredRole != null && desiredRole != User.Role.STUDENT) {
                return Page.empty(pageable);
            }
            usersPage = userRepository.findByBatchIdAndOptionalRole(batchId, desiredRole, pageable);
        } else if (desiredRole != null) {
            usersPage = userRepository.findByRole(desiredRole, pageable);
        } else {
            usersPage = userRepository.findAll(pageable);
        }

        java.util.List<Long> userIds = usersPage.getContent().stream().map(User::getId).toList();
        java.util.Map<Long, Long> batchByUserId = userIds.isEmpty()
            ? java.util.Map.of()
            : studentRepository.findByIdIn(userIds).stream()
                .filter(s -> s.getBatch() != null)
                .collect(java.util.stream.Collectors.toMap(Student::getId, s -> s.getBatch().getId()));

        return usersPage.map(u -> userMapper.toDto(u, batchByUserId.get(u.getId())));
    }

    /**
     * ADMIN can retrieve any user.
     * Any other authenticated user may only retrieve their own profile.
     */
    public UserDTO getUserById(Long id) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        if (!isAdmin) {
            // Non-admin may only see their own profile
            String currentEmail = auth != null ? auth.getName() : null;
            if (currentEmail == null || !currentEmail.equals(user.getEmail())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
            }
        }
        return toDto(user);
    }

    /**
     * ADMIN-only: update user fields including role.
     * When role changes, creates or removes associated Student/Teacher profile rows
     * to keep the database consistent (fixes F13).
     */
    @Transactional
    public UserDTO updateUser(Long id, UserUpdateRequest request) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        User.Role oldRole = user.getRole();
        User.Role newRole = request.role() != null ? parseRole(request.role()) : null;

        // Reject changing to legacy non-active roles to protect existing data
        if (newRole == User.Role.Deen || newRole == User.Role.Coordinator) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Role Deen and Coordinator are not assignable via this API");
        }

        // Email validation & uniqueness check if changing email
        boolean emailChanged = false;
        if (request.email() != null) {
            String trimmedEmail = request.email().trim();
            if (trimmedEmail.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email must not be blank");
            }
            emailChanged = !trimmedEmail.equals(user.getEmail());
            if (emailChanged && userRepository.findByEmail(trimmedEmail) != null) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
            }
        }

        // Prevent removing own admin role or demoting the last active ADMIN
        if (oldRole == User.Role.ADMIN && newRole != null && newRole != User.Role.ADMIN) {
            assertNotRemovingOwnAdminAccess(user, "Cannot remove your own admin role");
            assertNotLastActiveAdmin(user, "Cannot demote the last active admin");
        }

        // Prevent role change when dependent academic records exist
        if (newRole != null && newRole != oldRole) {
            assertCanLeaveCurrentProfile(user.getId(), oldRole, newRole);
        }

        userMapper.updateEntity(user, request, newRole);
        if (emailChanged || (newRole != null && newRole != oldRole)) {
            user.incrementTokenVersion();
        }
        User saved = userRepository.save(user);

        // Synchronise profile rows when role changes
        if (newRole != null && newRole != oldRole) {
            reconcileProfileRows(saved, oldRole, newRole);
        }

        // Update batch assignment if requested (only valid for STUDENT role)
        if (request.batchId() != null && saved.getRole() == User.Role.STUDENT) {
            Optional<Student> student = studentRepository.findById(saved.getId());
            if (student.isPresent()) {
                Batch batch = batchRepository.findById(request.batchId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Batch not found"));
                student.get().setBatch(batch);
                studentRepository.save(student.get());
            }
        }

        return toDto(saved);
    }

    /**
     * ADMIN-only: activate or deactivate a user account.
     */
    @Transactional
    public UserDTO updateUserStatus(Long id, UserStatusUpdateRequest request) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        boolean targetActive = Boolean.TRUE.equals(request.active());
        if (!targetActive) {
            assertNotRemovingOwnAdminAccess(user, "Cannot deactivate your own account");
            if (user.getRole() == User.Role.ADMIN) {
                assertNotLastActiveAdmin(user, "Cannot deactivate the last active admin");
            }
            if (user.isActive()) {
                user.incrementTokenVersion();
            }
        }
        user.setActive(targetActive);
        return toDto(userRepository.save(user));
    }

    /**
     * Any authenticated user: update own name and email only.
     * Changing email invalidates previously issued tokens.
     */
    @Transactional
    public UserDTO updateMyProfile(SelfProfileUpdateRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User user = userRepository.findByEmail(auth.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }

        if (request.name() != null) {
            String trimmedName = request.name().trim();
            if (trimmedName.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must not be blank");
            }
            user.setFullName(trimmedName);
        }

        if (request.email() != null) {
            String trimmedEmail = request.email().trim();
            if (trimmedEmail.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email must not be blank");
            }
            if (!trimmedEmail.equals(user.getEmail())) {
                if (userRepository.findByEmail(trimmedEmail) != null) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already in use");
                }
                user.setEmail(trimmedEmail);
                user.setUsername(trimmedEmail);
                user.incrementTokenVersion();
            }
        }

        return toDto(userRepository.save(user));
    }

    private void assertCanLeaveCurrentProfile(Long userId, User.Role oldRole, User.Role newRole) {
        if (oldRole == User.Role.STUDENT && newRole != User.Role.STUDENT
            && submissionRepository.existsByStudentId(userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change role of student with existing submissions");
        }
        if (oldRole == User.Role.TEACHER && newRole != User.Role.TEACHER
            && (sectionRepository.existsByTeacherId(userId) || assignmentRepository.existsByTeacherId(userId))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot change role of teacher with existing sections or assignments");
        }
    }

    /**
     * When a user's role changes, the Student/Teacher profile rows must be kept in sync:
     * - Switching to STUDENT: remove Teacher row (if any), create Student row (if missing).
     * - Switching to TEACHER: remove Student row (if any), create Teacher row (if missing).
     * - Switching to ADMIN: remove both profile rows (admin has no profile row).
     */
    private void reconcileProfileRows(User user, User.Role oldRole, User.Role newRole) {
        assertCanLeaveCurrentProfile(user.getId(), oldRole, newRole);
        if (newRole == User.Role.STUDENT) {
            teacherRepository.findById(user.getId()).ifPresent(teacherRepository::delete);
            if (!studentRepository.existsById(user.getId())) {
                Student student = new Student();
                student.setUser(user);
                studentRepository.save(student);
            }
        } else if (newRole == User.Role.TEACHER) {
            studentRepository.findById(user.getId()).ifPresent(studentRepository::delete);
            if (!teacherRepository.existsById(user.getId())) {
                Teacher teacher = new Teacher();
                teacher.setUser(user);
                teacherRepository.save(teacher);
            }
        } else if (newRole == User.Role.ADMIN) {
            studentRepository.findById(user.getId()).ifPresent(studentRepository::delete);
            teacherRepository.findById(user.getId()).ifPresent(teacherRepository::delete);
        }
    }

    /**
     * ADMIN-only: delete a user.
     * Returns 404 if the user does not exist (fixes F26).
     * Returns 409 if the user has dependent academic records (N6).
     */
    @Transactional
    public void deleteUser(Long id) {
        User target = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        assertNotRemovingOwnAdminAccess(target, "Cannot delete your own account");
        if (target.getRole() == User.Role.ADMIN) {
            assertNotLastActiveAdmin(target, "Cannot delete the last active admin");
        }
        if (submissionRepository.existsByStudentId(id)
            || sectionRepository.existsByTeacherId(id)
            || assignmentRepository.existsByTeacherId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Cannot delete user with dependent academic records; deactivate the user instead");
        }
        studentRepository.findById(id).ifPresent(studentRepository::delete);
        teacherRepository.findById(id).ifPresent(teacherRepository::delete);
        adminRepository.findById(id).ifPresent(adminRepository::delete);
        userRepository.deleteById(id);
    }

    /**
     * ADMIN-only: reset any user's password without knowing the current one.
     * Self-service password change uses changeMyPassword() instead.
     */
    @Transactional
    public void resetPassword(Long id, PasswordResetRequest request) {
        User user = userRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    /**
     * Any authenticated user can change their own password by providing their current password.
     * This prevents an attacker who has an active session from locking the real user out.
     */
    @Transactional
    public void changeMyPassword(PasswordChangeRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || auth.getName() == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        User user = userRepository.findByEmail(auth.getName());
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found");
        }
        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        user.incrementTokenVersion();
        userRepository.save(user);
    }

    private void assertNotRemovingOwnAdminAccess(User target, String message) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        String currentEmail = auth != null ? auth.getName() : null;
        if (currentEmail != null && currentEmail.equals(target.getEmail())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }

    private void assertNotLastActiveAdmin(User target, String message) {
        if (target.getRole() != User.Role.ADMIN) {
            return;
        }
        java.util.List<User> activeAdmins = userRepository.findActiveByRoleForUpdate(User.Role.ADMIN);
        boolean targetIsActiveAdmin = activeAdmins.stream().anyMatch(admin -> admin.getId().equals(target.getId()));
        boolean hasAnotherActiveAdmin = activeAdmins.stream().anyMatch(admin -> !admin.getId().equals(target.getId()));
        if (targetIsActiveAdmin && !hasAnotherActiveAdmin) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
    }

    public UserDTO toDto(User user) {
        return userMapper.toDto(user, getBatchId(user));
    }

    public Long getBatchId(User user) {
        return studentRepository.findById(user.getId())
            .map(student -> student.getBatch() != null ? student.getBatch().getId() : null)
            .orElse(null);
    }

    private User.Role parseRole(String role) {
        try {
            return User.Role.valueOf(role);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid role: " + role);
        }
    }
}
