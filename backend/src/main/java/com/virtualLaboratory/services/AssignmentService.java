package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.assignment.AssignmentCreateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentDTO;
import com.virtualLaboratory.dto.assignment.AssignmentUpdateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentWithStatusDTO;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.mapper.AssignmentMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AssignmentService {
    private final AssignmentRepository assignmentRepository;
    private final SectionRepository sectionRepository;
    private final ProgrammingLanguageRepository languageRepository;
    private final SubmissionRepository submissionRepository;
    private final CurrentUserService currentUserService;
    private final AssignmentMapper assignmentMapper;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             SectionRepository sectionRepository,
                             ProgrammingLanguageRepository languageRepository,
                             SubmissionRepository submissionRepository,
                             CurrentUserService currentUserService,
                             AssignmentMapper assignmentMapper) {
        this.assignmentRepository = assignmentRepository;
        this.sectionRepository = sectionRepository;
        this.languageRepository = languageRepository;
        this.submissionRepository = submissionRepository;
        this.currentUserService = currentUserService;
        this.assignmentMapper = assignmentMapper;
    }

    /**
     * ADMIN: returns all assignments (no teacher filter).
     * TEACHER: returns only their own assignments.
     */
    @Transactional(readOnly = true)
    public Page<AssignmentDTO> getTeacherAssignments(String status, Long sectionId, Pageable pageable) {
        User currentUser = currentUserService.getCurrentUser();

        Long teacherId = null;
        if (currentUser.getRole() == User.Role.TEACHER) {
            teacherId = currentUserService.getCurrentTeacher().getId();
        } else if (currentUser.getRole() != User.Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        Assignment.Status desiredStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                desiredStatus = Assignment.Status.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid assignment status: " + status);
            }
        }

        return assignmentRepository.findFiltered(teacherId, desiredStatus, sectionId, pageable)
            .map(assignmentMapper::toDto);
    }

    @Transactional
    public AssignmentDTO create(AssignmentCreateRequest request) {
        Teacher teacher = currentUserService.getCurrentTeacher();
        ProgrammingLanguage language = languageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));
        List<Section> sections = sectionRepository.findAllById(request.sectionIds());
        if (sections.size() != request.sectionIds().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid section id");
        }
        for (Section section : sections) {
            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Section is not assigned to you");
            }
        }

        Assignment assignment = new Assignment();
        assignment.setTitle(request.title());
        assignment.setDescription(request.description());
        assignment.setStarterCode(request.starterCode());
        assignment.setLanguage(language);
        assignment.setTeacher(teacher);
        assignment.setDueDate(request.dueDate());
        assignment.setMaxScore(request.maxScore() != null ? request.maxScore() : 100);
        assignment.setStatus(Assignment.Status.DRAFT);
        assignment.setSections(sections);
        return assignmentMapper.toDto(assignmentRepository.save(assignment));
    }

    @Transactional(readOnly = true)
    public AssignmentDTO getById(Long id) {
        Assignment assignment = assignmentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        var user = currentUserService.getCurrentUser();
        if (user.getRole() == User.Role.ADMIN) {
            return assignmentMapper.toDto(assignment);
        }
        if (user.getRole() == User.Role.TEACHER) {
            enforceAssignmentOwnership(assignment);
            return assignmentMapper.toDto(assignment);
        }
        if (user.getRole() == User.Role.STUDENT) {
            Student student = currentUserService.getCurrentStudent();
            boolean inSection = student.getSection() != null && assignment.getSections() != null
                && assignment.getSections().stream().anyMatch(s -> s.getId().equals(student.getSection().getId()));
            if (!inSection || assignment.getStatus() != Assignment.Status.PUBLISHED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment not visible");
            }
            return assignmentMapper.toDto(assignment);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    /**
     * ADMIN may update any assignment.
     * TEACHER may only update their own assignment.
     */
    @Transactional
    public AssignmentDTO update(Long id, AssignmentUpdateRequest request) {
        Assignment assignment = assignmentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceAssignmentOwnership(assignment);
        validatePublishedMaxScoreUpdate(assignment, request.maxScore());

        if (request.languageId() != null) {
            Long currentLangId = assignment.getLanguage() != null ? assignment.getLanguage().getId() : null;
            if (!request.languageId().equals(currentLangId)) {
                if (assignment.getStatus() != Assignment.Status.DRAFT) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Language can only be changed while assignment is DRAFT");
                }
                ProgrammingLanguage language = languageRepository.findById(request.languageId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));
                assignment.setLanguage(language);
            }
        }

        if (request.sectionIds() != null) {
            Set<Long> currentSectionIds = assignment.getSections() != null
                ? assignment.getSections().stream().map(Section::getId).collect(Collectors.toSet())
                : Set.of();
            Set<Long> requestedSectionIds = new HashSet<>(request.sectionIds());
            if (!requestedSectionIds.equals(currentSectionIds)) {
                if (assignment.getStatus() != Assignment.Status.DRAFT) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Sections can only be changed while assignment is DRAFT");
                }
                List<Section> sections = new ArrayList<>();
                if (!requestedSectionIds.isEmpty()) {
                    sections = sectionRepository.findAllById(requestedSectionIds);
                    if (sections.size() != requestedSectionIds.size()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid section id");
                    }
                    User currentUser = currentUserService.getCurrentUser();
                    if (currentUser.getRole() == User.Role.TEACHER) {
                        Teacher teacher = currentUserService.getCurrentTeacher();
                        for (Section section : sections) {
                            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                                    "Section is not assigned to you");
                            }
                        }
                    }
                }
                assignment.setSections(sections);
            }
        }

        if (request.title() != null) {
            assignment.setTitle(request.title());
        }
        if (request.description() != null) {
            assignment.setDescription(request.description());
        }
        if (request.starterCode() != null) {
            assignment.setStarterCode(request.starterCode());
        }
        if (request.dueDate() != null) {
            assignment.setDueDate(request.dueDate());
        }
        if (request.maxScore() != null) {
            assignment.setMaxScore(request.maxScore());
        }
        return assignmentMapper.toDto(assignmentRepository.save(assignment));
    }

    private void validatePublishedMaxScoreUpdate(Assignment assignment, Integer newMaxScore) {
        if (assignment.getStatus() != Assignment.Status.PUBLISHED || newMaxScore == null) {
            return;
        }
        boolean hasGradeAboveNewMaxScore = submissionRepository.existsByAssignmentIdAndStatusAndMarksGreaterThan(
            assignment.getId(),
            Submission.Status.GRADED,
            newMaxScore
        );
        if (hasGradeAboveNewMaxScore) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Published assignment has graded submissions above the requested max score"
            );
        }
    }

    /**
     * ADMIN may delete any assignment.
     * TEACHER may only delete their own assignment.
     */
    @Transactional
    public void delete(Long id) {
        Assignment assignment = assignmentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceAssignmentOwnership(assignment);

        if (assignment.getStatus() == Assignment.Status.PUBLISHED
            && !submissionRepository.findByAssignmentId(id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Published assignment has submissions");
        }
        assignmentRepository.delete(assignment);
    }

    /**
     * ADMIN may publish any assignment.
     * TEACHER may only publish their own assignment.
     */
    @Transactional
    public AssignmentDTO publish(Long id) {
        Assignment assignment = assignmentRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceAssignmentOwnership(assignment);

        if (assignment.getSections() == null || assignment.getSections().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Assignment must be assigned to at least one section before publishing");
        }
        if (assignment.getDueDate() == null || !assignment.getDueDate().isAfter(LocalDateTime.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Assignment due date must be in the future before publishing");
        }
        if (assignment.getLanguage() == null || !assignment.getLanguage().isActive()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Assignment language must be active before publishing");
        }

        assignment.setStatus(Assignment.Status.PUBLISHED);
        return assignmentMapper.toDto(assignmentRepository.save(assignment));
    }

    @Transactional(readOnly = true)
    public List<AssignmentWithStatusDTO> getStudentAssignments() {
        Student student = currentUserService.getCurrentStudent();
        if (student.getSection() == null) {
            return List.of();
        }
        List<Assignment> assignments = assignmentRepository.findBySectionsId(student.getSection().getId()).stream()
            .filter(a -> a.getStatus() == Assignment.Status.PUBLISHED)
            .collect(Collectors.toList());
        return assignments.stream()
            .map(assignment -> {
                AssignmentDTO dto = assignmentMapper.toDto(assignment);
                return new AssignmentWithStatusDTO(
                    dto.id(),
                    dto.title(),
                    dto.description(),
                    dto.starterCode(),
                    dto.languageId(),
                    dto.sectionIds(),
                    dto.dueDate(),
                    dto.maxScore(),
                    dto.status(),
                    dto.teacherId(),
                    submissionStatus(assignment.getId(), student.getId())
                );
            })
            .collect(Collectors.toList());
    }

    /**
     * ADMIN may assign any section to any DRAFT assignment.
     * TEACHER may only assign sections they own to their own DRAFT assignments.
     */
    @Transactional
    public void assignSection(Long assignmentId, Long sectionId) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        Section section = sectionRepository.findById(sectionId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));

        enforceAssignmentOwnership(assignment);
        if (assignment.getStatus() != Assignment.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Sections can only be changed while assignment is DRAFT");
        }
        // For TEACHER, also verify section ownership
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.TEACHER) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Section is not assigned to you");
            }
        }

        List<Section> sections = assignment.getSections() != null
            ? new ArrayList<>(assignment.getSections())
            : new ArrayList<>();
        if (sections.stream().noneMatch(existing -> existing.getId().equals(sectionId))) {
            sections.add(section);
        }
        assignment.setSections(sections);
        assignmentRepository.save(assignment);
    }

    @Transactional
    public void unassignSection(Long assignmentId, Long sectionId) {
        Assignment assignment = assignmentRepository.findById(assignmentId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceAssignmentOwnership(assignment);
        if (assignment.getStatus() != Assignment.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Sections can only be changed while assignment is DRAFT");
        }

        if (assignment.getSections() != null) {
            assignment.setSections(assignment.getSections().stream()
                .filter(s -> !s.getId().equals(sectionId))
                .collect(Collectors.toList()));
        }
        assignmentRepository.save(assignment);
    }

    /**
     * Throws 403 if the current user is a TEACHER and does not own the assignment.
     * ADMIN is always allowed.
     */
    private void enforceAssignmentOwnership(Assignment assignment) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.ADMIN) {
            return; // ADMIN may access any assignment
        }
        Teacher teacher = currentUserService.getCurrentTeacher();
        if (assignment.getTeacher() == null || !assignment.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment belongs to another teacher");
        }
    }

    private String submissionStatus(Long assignmentId, Long studentId) {
        Submission submission = submissionRepository.findByAssignmentIdAndStudentId(assignmentId, studentId);
        return submission != null ? submission.getStatus().name() : "PENDING";
    }
}
