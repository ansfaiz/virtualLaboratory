package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.submission.SubmissionCreateRequest;
import com.virtualLaboratory.dto.submission.SubmissionDTO;
import com.virtualLaboratory.dto.submission.SubmissionGradeRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunResponse;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.execution.CodeExecutionService;
import com.virtualLaboratory.mapper.SubmissionMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class SubmissionService {
    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final ProgrammingLanguageRepository programmingLanguageRepository;
    private final StudentRepository studentRepository;
    private final SectionRepository sectionRepository;
    private final CurrentUserService currentUserService;
    private final SubmissionMapper submissionMapper;
    private final CodeExecutionService codeExecutionService;

    public SubmissionService(SubmissionRepository submissionRepository,
                             AssignmentRepository assignmentRepository,
                             ProgrammingLanguageRepository programmingLanguageRepository,
                             StudentRepository studentRepository,
                             SectionRepository sectionRepository,
                             CurrentUserService currentUserService,
                             SubmissionMapper submissionMapper,
                             CodeExecutionService codeExecutionService) {
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.programmingLanguageRepository = programmingLanguageRepository;
        this.studentRepository = studentRepository;
        this.sectionRepository = sectionRepository;
        this.currentUserService = currentUserService;
        this.submissionMapper = submissionMapper;
        this.codeExecutionService = codeExecutionService;
    }

    /**
     * TEACHER-only (college-scoped): returns submissions for the teacher's own assignments.
     */
    @Transactional(readOnly = true)
    public Page<SubmissionDTO> getSubmissions(Long assignmentId, String status, Long sectionId, Pageable pageable) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Teacher teacher = currentUserService.getCurrentTeacher();

        if (assignmentId != null && assignmentRepository.findByIdAndCollegeId(assignmentId, collegeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found");
        }
        if (sectionId != null && sectionRepository.findByIdAndCollegeId(sectionId, collegeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found");
        }

        Submission.Status desiredStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                desiredStatus = Submission.Status.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid submission status: " + status);
            }
        }

        return submissionRepository.findFilteredByCollegeId(collegeId, teacher.getId(), assignmentId, desiredStatus, sectionId, pageable)
            .map(submissionMapper::toDto);
    }

    @Transactional
    public SubmissionDTO createSubmission(SubmissionCreateRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Student currentStudent = currentUserService.getCurrentStudent();
        Student student = studentRepository.findLockedByIdAndCollegeId(currentStudent.getId(), college.getId())
            .orElse(currentStudent);
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(request.assignmentId(), college.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        if (assignment.getStatus() != Assignment.Status.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment is not published");
        }
        boolean inSection = student.getSection() != null
            && assignment.getSections().stream().anyMatch(s -> s.getId().equals(student.getSection().getId()));
        if (!inSection) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment not assigned to your section");
        }

        if (assignment.getDueDate() != null && Instant.now().isAfter(assignment.getDueDate())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assignment due date has passed");
        }

        ProgrammingLanguage language = programmingLanguageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));
        if (!language.getId().equals(assignment.getLanguage().getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Language does not match assignment language");
        }

        List<Submission> existingList = submissionRepository.findAllByAssignmentIdAndStudentIdAndCollegeIdOrderByIdDesc(
            assignment.getId(), student.getId(), college.getId());
        if (existingList.stream().anyMatch(s -> s.getStatus() == Submission.Status.GRADED)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Submission has already been graded");
        }
        if (!existingList.isEmpty()) {
            Submission existing = existingList.get(0);
            existing.setCode(request.code());
            existing.setSubmitAt(Instant.now());
            existing.setStatus(Submission.Status.SUBMITTED);
            return submissionMapper.toDto(submissionRepository.save(existing));
        }

        Submission submission = new Submission();
        submission.setCollege(college);
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setCode(request.code());
        submission.setSubmitAt(Instant.now());
        submission.setStatus(Submission.Status.SUBMITTED);
        return submissionMapper.toDto(submissionRepository.save(submission));
    }

    /**
     * STUDENT-only in an ACTIVE college (enforced via CurrentUserService + @PreAuthorize).
     */
    @Transactional(readOnly = true)
    public SubmissionRunResponse run(SubmissionRunRequest request) {
        currentUserService.requireCurrentCollegeId();
        currentUserService.getCurrentStudent();
        return codeExecutionService.execute(request);
    }

    @Transactional(readOnly = true)
    public SubmissionDTO getSubmission(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Submission submission = submissionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));
        User user = currentUserService.getCurrentUser();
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
     * TEACHER-only (college-scoped): grade submissions for their own assignments.
     */
    @Transactional
    public SubmissionDTO grade(Long id, SubmissionGradeRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Submission submission = submissionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found"));

        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Teacher teacher = currentUserService.getCurrentTeacher();
        Assignment assignment = submission.getAssignment();
        if (assignment == null || assignment.getTeacher() == null
            || !assignment.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Cannot grade submissions for another teacher's assignment");
        }

        Integer maxScore = assignment.getMaxScore();
        if (maxScore != null && request.score() > maxScore) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score exceeds max score");
        }
        submission.setMarks(request.score());
        submission.setFeedback(request.feedback());
        submission.setStatus(Submission.Status.GRADED);
        return submissionMapper.toDto(submissionRepository.save(submission));
    }

    @Transactional(readOnly = true)
    public List<SubmissionDTO> getAssignmentSubmissions(Long assignmentId) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(assignmentId, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        User user = currentUserService.getCurrentUser();
        if (user.getRole() == User.Role.STUDENT) {
            Student student = currentUserService.getCurrentStudent();
            return submissionRepository.findFirstByAssignmentIdAndStudentIdAndCollegeIdOrderByIdDesc(
                    assignment.getId(), student.getId(), collegeId)
                .map(s -> List.of(submissionMapper.toDto(s)))
                .orElse(List.of());
        }
        if (user.getRole() == User.Role.TEACHER) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            if (assignment.getTeacher() == null || !assignment.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment belongs to another teacher");
            }
            return submissionRepository.findByAssignmentIdAndCollegeId(assignment.getId(), collegeId).stream()
                .map(submissionMapper::toDto)
                .collect(Collectors.toList());
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    @Transactional(readOnly = true)
    public List<SubmissionDTO> getMySubmissions() {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Student student = currentUserService.getCurrentStudent();
        return submissionRepository.findByStudentIdAndCollegeId(student.getId(), collegeId).stream()
            .map(submissionMapper::toDto)
            .collect(Collectors.toList());
    }
}
