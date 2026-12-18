package com.virtualLaboratory.services;

import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.exception.UnauthorizedException;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.LinkedHashSet;
import java.util.Set;

@Service
public class CurrentUserService {
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;

    public CurrentUserService(UserRepository userRepository,
                              TeacherRepository teacherRepository,
                              StudentRepository studentRepository,
                              DeanAppointmentRepository deanAppointmentRepository,
                              CoordinatorAppointmentRepository coordinatorAppointmentRepository) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
    }

    @Transactional(readOnly = true)
    public User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        String email = authentication != null ? authentication.getName() : null;
        if (email == null) {
            throw new UnauthorizedException("Unauthenticated");
        }
        String normalized = EmailReservationService.normalizeEmail(email);
        return userRepository.findWithCollegeByEmailIgnoreCase(normalized)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    @Transactional(readOnly = true)
    public boolean isGlobalAdmin() {
        return getCurrentUser().getRole() == User.Role.GLOBAL_ADMIN;
    }

    @Transactional(readOnly = true)
    public College requireCurrentCollege() {
        User user = getCurrentUser();
        if (user.getRole() == User.Role.GLOBAL_ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Platform administrator cannot access college-scoped resources");
        }
        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not active");
        }
        College college = user.getCollege();
        if (college == null || college.getStatus() != College.Status.ACTIVE) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "College is suspended or unavailable");
        }
        if (user.getRole() == User.Role.DEAN
            && !deanAppointmentRepository.existsByCollegeIdAndUserIdAndActiveTrue(college.getId(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active Dean appointment required");
        }
        return college;
    }

    @Transactional(readOnly = true)
    public Long requireCurrentCollegeId() {
        return requireCurrentCollege().getId();
    }

    @Transactional(readOnly = true)
    public Teacher getCurrentTeacher() {
        User user = getCurrentUser();
        Long collegeId = requireCurrentCollegeId();
        return teacherRepository.findByIdAndCollegeId(user.getId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
    }

    @Transactional(readOnly = true)
    public Student getCurrentStudent() {
        User user = getCurrentUser();
        Long collegeId = requireCurrentCollegeId();
        return studentRepository.findByIdAndCollegeId(user.getId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
    }

    @Transactional(readOnly = true)
    public Set<Long> getCurrentCoordinatorBatchIds() {
        User user = getCurrentUser();
        if (user.getRole() != User.Role.TEACHER || user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            return Set.of();
        }
        College college = requireCurrentCollege();
        return new LinkedHashSet<>(
            coordinatorAppointmentRepository.findActiveBatchIdsByTeacherIdAndCollegeId(user.getId(), college.getId())
        );
    }

    @Transactional(readOnly = true)
    public void requireCoordinatorBatchScope(Long batchId) {
        if (batchId == null || !getCurrentCoordinatorBatchIds().contains(batchId)) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Coordinator authority is restricted to explicitly assigned batches"
            );
        }
    }
}
