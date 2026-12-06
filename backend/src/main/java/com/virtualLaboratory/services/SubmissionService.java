package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.submission.SubmissionCreateRequest;
import com.virtualLaboratory.dto.submission.SubmissionDTO;
import com.virtualLaboratory.dto.submission.SubmissionGradeRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunResponse;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.mapper.SubmissionMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubmissionService {
    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final ProgrammingLanguageRepository programmingLanguageRepository;
    private final StudentRepository studentRepository;
    private final CurrentUserService currentUserService;
    private final SubmissionMapper submissionMapper;

    public SubmissionService(SubmissionRepository submissionRepository,
                             AssignmentRepository assignmentRepository,
                             ProgrammingLanguageRepository programmingLanguageRepository,
                             StudentRepository studentRepository,
                             CurrentUserService currentUserService,
                             SubmissionMapper submissionMapper) {
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.programmingLanguageRepository = programmingLanguageRepository;
        this.studentRepository = studentRepository;
        this.currentUserService = currentUserService;
        this.submissionMapper = submissionMapper;
    }

    /**
     * ADMIN: returns all submissions (no teacher filter).
     * TEACHER: returns only submissions for their own assignments.
     */
    public Page<SubmissionDTO> getSubmissions(Long assignmentId, String status, Long sectionId, Pageable pageable) {
        User currentUser = currentUserService.getCurrentUser();
        Long teacherId = null;
        if (currentUser.getRole() == User.Role.TEACHER) {
            teacherId = currentUserService.getCurrentTeacher().getId();
        } else if (currentUser.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        Submission.Status desiredStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                desiredStatus = Submission.Status.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid submission status: " + status);
            }
        }

        return submissionRepository.findFiltered(teacherId, assignmentId, desiredStatus, sectionId, pageable)
            .map(submissionMapper::toDto);
    }

    @Transactional
    public SubmissionDTO createSubmission(SubmissionCreateRequest request) {
        Student currentStudent = currentUserService.getCurrentStudent();
        Student student = studentRepository.findLockedById(currentStudent.getId())
            .orElse(currentStudent);
        Assignment assignment = assignmentRepository.findById(request.assignmentId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        // Student can only submit to published assignments in their own section
        if (assignment.getStatus() != Assignment.Status.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment is not published");
        }
        boolean inSection = student.getSection() != null && assignment.getSections() != null
            && assignment.getSections().stream().anyMatch(s -> s.getId().equals(student.getSection().getId()));
        if (!inSection) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment not assigned to your section");
        }

        // Enforce due-date policy (N3): reject submissions after dueDate with 409 Conflict
        if (assignment.getDueDate() != null && LocalDateTime.now().isAfter(assignment.getDueDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assignment due date has passed");
        }

        // Language must match assignment language
        ProgrammingLanguage language = programmingLanguageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));
        if (!language.getId().equals(assignment.getLanguage().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Language does not match assignment language");
        }

        // Single-submission model (N3): reject resubmission once GRADED, otherwise update existing ungraded submission
        List<Submission> existingList = submissionRepository.findAllByAssignmentIdAndStudentIdOrderByIdDesc(
            assignment.getId(), student.getId());
        if (existingList.stream().anyMatch(s -> s.getStatus() == Submission.Status.GRADED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Submission has already been graded");
        }
        if (!existingList.isEmpty()) {
            Submission existing = existingList.get(0);
            existing.setCode(request.code());
            existing.setSubmitAt(LocalDateTime.now());
            existing.setStatus(Submission.Status.SUBMITTED);
            return submissionMapper.toDto(submissionRepository.save(existing));
        }

        Submission submission = new Submission();
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setCode(request.code());
        submission.setSubmitAt(LocalDateTime.now());
        submission.setStatus(Submission.Status.SUBMITTED);
        return submissionMapper.toDto(submissionRepository.save(submission));
    }

    /**
     * Code execution stub — returns a fixed message.
     * Real Judge0 integration requires external infrastructure.
     * Only accessible by STUDENT (enforced at controller level via @PreAuthorize).
     */
    public SubmissionRunResponse run(SubmissionRunRequest request) {
        ProgrammingLanguage language = programmingLanguageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));
        if (!language.isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Language is not active");
        }
        return new SubmissionRunResponse(
            "Code received successfully!\n\nCode execution is temporarily unavailable.",
            "",
            -1,
            0L
        );
    }

    /**
     * ADMIN: any submission.
     * TEACHER: only submissions for assignments they own.
     * STUDENT: their own submission only.
     */
    public SubmissionDTO getSubmission(Long id) {
        Submission submission = submissionRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
        User user = currentUserService.getCurrentUser();
        if (user.getRole() == User.Role.ADMIN) {
            return submissionMapper.toDto(submission);
        }
        if (user.getRole() == User.Role.TEACHER) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            Assignment assignment = submission.getAssignment();
            if (assignment == null || assignment.getTeacher() == null
                || !assignment.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot access submissions for another teacher's assignment");
            }
            return submissionMapper.toDto(submission);
        }
        if (user.getRole() == User.Role.STUDENT) {
            Student student = currentUserService.getCurrentStudent();
            if (submission.getStudent() == null || !submission.getStudent().getId().equals(student.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed");
            }
            return submissionMapper.toDto(submission);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    /**
     * ADMIN may grade any submission.
     * TEACHER may only grade submissions for assignments they own (fixes F09).
     */
    @Transactional
    public SubmissionDTO grade(Long id, SubmissionGradeRequest request) {
        Submission submission = submissionRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));

        // Enforce grading ownership for TEACHER
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.TEACHER) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            Assignment assignment = submission.getAssignment();
            if (assignment == null || assignment.getTeacher() == null
                || !assignment.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot grade submissions for another teacher's assignment");
            }
        }

        Integer maxScore = submission.getAssignment() != null ? submission.getAssignment().getMaxScore() : null;
        if (maxScore != null && request.score() > maxScore) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score exceeds max score");
        }
        submission.setMarks(request.score());
        submission.setFeedback(request.feedback());
        submission.setStatus(Submission.Status.GRADED);
        return submissionMapper.toDto(submissionRepository.save(submission));
    }

    /**
     * Returns all submissions for an assignment.
     * STUDENT: only their own submission.
     * TEACHER: only submissions for their own assignment.
     * ADMIN: all submissions for the assignment.
     */
    public List<SubmissionDTO> getAssignmentSubmissions(Long assignmentId) {
        User user = currentUserService.getCurrentUser();
        if (user.getRole() == User.Role.STUDENT) {
            Student student = currentUserService.getCurrentStudent();
            Submission submission = submissionRepository.findByAssignmentIdAndStudentId(assignmentId, student.getId());
            return submission != null ? List.of(submissionMapper.toDto(submission)) : List.of();
        }
        if (user.getRole() == User.Role.TEACHER) {
            Assignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
            Teacher teacher = currentUserService.getCurrentTeacher();
            if (assignment.getTeacher() == null || !assignment.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment belongs to another teacher");
            }
            return submissionRepository.findByAssignmentId(assignmentId).stream()
                .map(submissionMapper::toDto)
                .collect(Collectors.toList());
        }
        if (user.getRole() == User.Role.ADMIN) {
            return submissionRepository.findByAssignmentId(assignmentId).stream()
                .map(submissionMapper::toDto)
                .collect(Collectors.toList());
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    /** STUDENT only — returns all of their own submissions (accessible via @PreAuthorize). */
    public List<SubmissionDTO> getMySubmissions() {
        Student student = currentUserService.getCurrentStudent();
        return submissionRepository.findByStudentId(student.getId()).stream()
            .map(submissionMapper::toDto)
            .collect(Collectors.toList());
    }
}
