package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.dean.CoordinatorAppointRequest;
import com.virtualLaboratory.dto.dean.CoordinatorAppointmentDTO;
import com.virtualLaboratory.dto.dean.CoordinatorReassignRequest;
import com.virtualLaboratory.dto.dean.CoordinatorRevokeRequest;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CoordinatorAppointment;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.notifications.NotificationEvent;
import com.virtualLaboratory.notifications.NotificationPort;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class DeanCoordinatorService {
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    private final BatchRepository batchRepository;
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final CurrentUserService currentUserService;
    private final NotificationPort notificationPort;

    public DeanCoordinatorService(CoordinatorAppointmentRepository coordinatorAppointmentRepository,
                                  BatchRepository batchRepository,
                                  UserRepository userRepository,
                                  TeacherRepository teacherRepository,
                                  CurrentUserService currentUserService,
                                  NotificationPort notificationPort) {
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
        this.batchRepository = batchRepository;
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.currentUserService = currentUserService;
        this.notificationPort = notificationPort;
    }

    @Transactional(readOnly = true)
    public List<CoordinatorAppointmentDTO> listAppointments() {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        return coordinatorAppointmentRepository.findByCollegeIdWithDetails(collegeId).stream()
            .map(this::toDto)
            .toList();
    }

    @Transactional
    public CoordinatorAppointmentDTO appoint(CoordinatorAppointRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Long collegeId = college.getId();
        User dean = currentUserService.getCurrentUser();

        Batch batch = batchRepository.findLockedByIdAndCollegeId(request.batchId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        User teacherUser = lockEligibleTeacherUser(request.teacherUserId(), collegeId);
        Teacher teacher = teacherRepository.findWithDepartmentByIdAndCollegeId(teacherUser.getId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found"));

        if (coordinatorAppointmentRepository.findActiveByBatchIdAndCollegeIdForUpdate(batch.getId(), collegeId).isPresent()) {
            throw new ConflictException("This batch already has an active coordinator; use reassign instead");
        }

        CoordinatorAppointment appointment = createActiveAppointment(college, batch, teacher, dean, Instant.now());
        teacherUser.incrementTokenVersion();
        userRepository.saveAndFlush(teacherUser);

        notificationPort.publish(new NotificationEvent(
            collegeId,
            teacherUser.getId(),
            NotificationEvent.COORDINATOR_APPOINTED,
            "Batch Coordinator Appointed",
            "You have been appointed Coordinator for batch " + batch.getName() + " (" + batch.getYear() + ").",
            "/coordinator",
            "coord-appointed:" + appointment.getId()
        ));

        return toDto(appointment);
    }

    @Transactional
    public CoordinatorAppointmentDTO revoke(Long appointmentId, CoordinatorRevokeRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        User dean = currentUserService.getCurrentUser();

        CoordinatorAppointment appointment = coordinatorAppointmentRepository
            .findLockedByIdAndCollegeId(appointmentId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Coordinator appointment not found"));
        if (!appointment.isActive()) {
            throw new ConflictException("Coordinator appointment is already revoked");
        }

        Instant now = Instant.now();
        appointment.setActive(false);
        appointment.setRevokedBy(dean);
        appointment.setRevokedAt(now);
        appointment.setRevokeReason(trimToNull(request != null ? request.reason() : null));
        CoordinatorAppointment saved = coordinatorAppointmentRepository.saveAndFlush(appointment);

        User teacherUser = userRepository.findLockedByIdAndCollegeId(appointment.getTeacher().getId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Teacher user not found"));
        teacherUser.incrementTokenVersion();
        userRepository.saveAndFlush(teacherUser);

        notificationPort.publish(new NotificationEvent(
            collegeId,
            teacherUser.getId(),
            NotificationEvent.COORDINATOR_REVOKED,
            "Batch Coordinator Role Revoked",
            "Your Coordinator appointment for batch " + appointment.getBatch().getName()
                + " (" + appointment.getBatch().getYear() + ") has been revoked.",
            "/teacher",
            "coord-revoked:" + saved.getId()
        ));

        return toDto(saved);
    }

    @Transactional
    public CoordinatorAppointmentDTO reassignBatchCoordinator(Long batchId, CoordinatorReassignRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Long collegeId = college.getId();
        User dean = currentUserService.getCurrentUser();

        Batch batch = batchRepository.findLockedByIdAndCollegeId(batchId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        User incomingUser = lockEligibleTeacherUser(request.teacherUserId(), collegeId);
        Teacher incomingTeacher = teacherRepository.findWithDepartmentByIdAndCollegeId(incomingUser.getId(), collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Teacher profile not found"));

        Instant now = Instant.now();
        CoordinatorAppointment currentActive = coordinatorAppointmentRepository
            .findActiveByBatchIdAndCollegeIdForUpdate(batch.getId(), collegeId)
            .orElse(null);

        if (currentActive != null) {
            if (currentActive.getTeacher().getId().equals(incomingTeacher.getId())) {
                throw new ConflictException("Selected teacher is already the active coordinator for this batch");
            }
            currentActive.setActive(false);
            currentActive.setRevokedBy(dean);
            currentActive.setRevokedAt(now);
            String reason = trimToNull(request.reason());
            currentActive.setRevokeReason(reason != null ? reason : "Reassigned to another coordinator");
            coordinatorAppointmentRepository.saveAndFlush(currentActive);

            User outgoingUser = userRepository.findLockedByIdAndCollegeId(currentActive.getTeacher().getId(), collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Outgoing coordinator user not found"));
            outgoingUser.incrementTokenVersion();
            userRepository.saveAndFlush(outgoingUser);

            notificationPort.publish(new NotificationEvent(
                collegeId,
                outgoingUser.getId(),
                NotificationEvent.COORDINATOR_REVOKED,
                "Batch Coordinator Reassigned",
                "Your Coordinator appointment for batch " + batch.getName()
                    + " (" + batch.getYear() + ") was reassigned.",
                "/teacher",
                "coord-revoked:" + currentActive.getId()
            ));
        }

        CoordinatorAppointment appointed = createActiveAppointment(college, batch, incomingTeacher, dean, now);
        incomingUser.incrementTokenVersion();
        userRepository.saveAndFlush(incomingUser);

        notificationPort.publish(new NotificationEvent(
            collegeId,
            incomingUser.getId(),
            NotificationEvent.COORDINATOR_APPOINTED,
            "Batch Coordinator Appointed",
            "You have been appointed Coordinator for batch " + batch.getName() + " (" + batch.getYear() + ").",
            "/coordinator",
            "coord-appointed:" + appointed.getId()
        ));

        return toDto(appointed);
    }

    private User lockEligibleTeacherUser(Long teacherUserId, Long collegeId) {
        User teacherUser = userRepository.findLockedByIdAndCollegeId(teacherUserId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
        if (teacherUser.getRole() != User.Role.TEACHER) {
            throw new BadRequestException("Only teacher accounts can be appointed as batch coordinators");
        }
        if (teacherUser.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new ConflictException("Only active teachers can be appointed as batch coordinators");
        }
        return teacherUser;
    }

    private CoordinatorAppointment createActiveAppointment(
            College college,
            Batch batch,
            Teacher teacher,
            User dean,
            Instant now) {
        CoordinatorAppointment appointment = new CoordinatorAppointment();
        appointment.setCollege(college);
        appointment.setBatch(batch);
        appointment.setTeacher(teacher);
        appointment.setActive(true);
        appointment.setAppointedBy(dean);
        appointment.setAppointedAt(now);
        try {
            return coordinatorAppointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("This batch already has an active coordinator", ex);
        }
    }

    private CoordinatorAppointmentDTO toDto(CoordinatorAppointment c) {
        Batch batch = c.getBatch();
        Teacher teacher = c.getTeacher();
        User teacherUser = teacher != null ? teacher.getUser() : null;
        return new CoordinatorAppointmentDTO(
            c.getId(),
            c.getCollege().getId(),
            batch != null ? batch.getId() : null,
            batch != null ? batch.getName() : null,
            batch != null ? batch.getYear() : null,
            teacher != null ? teacher.getId() : null,
            teacherUser != null ? teacherUser.getFullName() : null,
            teacherUser != null ? teacherUser.getEmail() : null,
            teacher != null ? teacher.getEmployeeId() : null,
            teacher != null && teacher.getDepartment() != null ? teacher.getDepartment().getName() : null,
            c.isActive(),
            c.getAppointedBy() != null ? c.getAppointedBy().getFullName() : null,
            c.getAppointedAt(),
            c.getRevokedBy() != null ? c.getRevokedBy().getFullName() : null,
            c.getRevokedAt(),
            c.getRevokeReason()
        );
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
