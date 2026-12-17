package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.assignment.AssignmentCreateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentDTO;
import com.virtualLaboratory.dto.assignment.AssignmentUpdateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentWithStatusDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.AssignmentSection;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.mapper.AssignmentMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.AssignmentSectionRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AssignmentService {
    private final AssignmentRepository assignmentRepository;
    private final AssignmentSectionRepository assignmentSectionRepository;
    private final SectionRepository sectionRepository;
    private final ProgrammingLanguageRepository languageRepository;
    private final SubmissionRepository submissionRepository;
    private final CurrentUserService currentUserService;
    private final AssignmentMapper assignmentMapper;

    public AssignmentService(AssignmentRepository assignmentRepository,
                             AssignmentSectionRepository assignmentSectionRepository,
                             SectionRepository sectionRepository,
                             ProgrammingLanguageRepository languageRepository,
                             SubmissionRepository submissionRepository,
                             CurrentUserService currentUserService,
                             AssignmentMapper assignmentMapper) {
        this.assignmentRepository = assignmentRepository;
        this.assignmentSectionRepository = assignmentSectionRepository;
        this.sectionRepository = sectionRepository;
        this.languageRepository = languageRepository;
        this.submissionRepository = submissionRepository;
        this.currentUserService = currentUserService;
        this.assignmentMapper = assignmentMapper;
    }

    /**
     * TEACHER-only (college-scoped): returns only the authenticated teacher's assignments.
     */
    @Transactional(readOnly = true)
    public Page<AssignmentDTO> getTeacherAssignments(String status, Long sectionId, Pageable pageable) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Teacher teacher = currentUserService.getCurrentTeacher();

        Assignment.Status desiredStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                desiredStatus = Assignment.Status.valueOf(status);
            } catch (IllegalArgumentException ex) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid assignment status: " + status);
            }
        }

        if (sectionId != null && sectionRepository.findByIdAndCollegeId(sectionId, collegeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found");
        }

        return assignmentRepository.findFilteredByCollegeId(collegeId, teacher.getId(), desiredStatus, sectionId, pageable)
            .map(assignmentMapper::toDto);
    }

    @Transactional
    public AssignmentDTO create(AssignmentCreateRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Teacher teacher = currentUserService.getCurrentTeacher();
        ProgrammingLanguage language = languageRepository.findById(request.languageId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Language not found"));

        Set<Long> uniqueSectionIds = new LinkedHashSet<>(request.sectionIds());
        List<Section> sections = sectionRepository.findByIdInAndCollegeId(uniqueSectionIds, college.getId());
        if (sections.size() != uniqueSectionIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid section id");
        }
        for (Section section : sections) {
            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Section is not assigned to you");
            }
        }

        Assignment assignment = new Assignment();
        assignment.setCollege(college);
        assignment.setTitle(request.title());
        assignment.setDescription(request.description());
        assignment.setStarterCode(request.starterCode());
        assignment.setLanguage(language);
        assignment.setTeacher(teacher);
        assignment.setDueDate(request.dueDate());
        assignment.setMaxScore(request.maxScore() != null ? request.maxScore() : 100);
        assignment.setStatus(Assignment.Status.DRAFT);
        Assignment saved = assignmentRepository.save(assignment);

        List<AssignmentSection> links = saveSectionLinks(college, saved, sections);
        saved.setAssignmentSections(links);
        return assignmentMapper.toDto(saved);
    }

    @Transactional(readOnly = true)
    public AssignmentDTO getById(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        User user = currentUserService.getCurrentUser();
        if (user.getRole() == User.Role.TEACHER) {
            enforceTeacherOwnership(assignment);
            return assignmentMapper.toDto(assignment);
        }
        if (user.getRole() == User.Role.STUDENT) {
            Student student = currentUserService.getCurrentStudent();
            boolean inSection = student.getSection() != null
                && assignment.getSections().stream().anyMatch(s -> s.getId().equals(student.getSection().getId()));
            if (!inSection || assignment.getStatus() != Assignment.Status.PUBLISHED) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment not visible");
            }
            return assignmentMapper.toDto(assignment);
        }
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
    }

    @Transactional
    public AssignmentDTO update(Long id, AssignmentUpdateRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(id, college.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceTeacherOwnership(assignment);
        validatePublishedMaxScoreUpdate(assignment, college.getId(), request.maxScore());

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
            Set<Long> currentSectionIds = assignment.getSections().stream()
                .map(Section::getId)
                .collect(Collectors.toSet());
            Set<Long> requestedSectionIds = new HashSet<>(request.sectionIds());
            if (!requestedSectionIds.equals(currentSectionIds)) {
                if (assignment.getStatus() != Assignment.Status.DRAFT) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Sections can only be changed while assignment is DRAFT");
                }
                List<Section> sections = new ArrayList<>();
                if (!requestedSectionIds.isEmpty()) {
                    sections = sectionRepository.findByIdInAndCollegeId(requestedSectionIds, college.getId());
                    if (sections.size() != requestedSectionIds.size()) {
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid section id");
                    }
                    Teacher teacher = currentUserService.getCurrentTeacher();
                    for (Section section : sections) {
                        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Section is not assigned to you");
                        }
                    }
                }
                assignmentSectionRepository.deleteByAssignmentIdAndCollegeId(assignment.getId(), college.getId());
                List<AssignmentSection> newLinks = saveSectionLinks(college, assignment, sections);
                assignment.setAssignmentSections(newLinks);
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

    private void validatePublishedMaxScoreUpdate(Assignment assignment, Long collegeId, Integer newMaxScore) {
        if (assignment.getStatus() != Assignment.Status.PUBLISHED || newMaxScore == null) {
            return;
        }
        boolean hasGradeAboveNewMaxScore = submissionRepository.existsByAssignmentIdAndCollegeIdAndStatusAndMarksGreaterThan(
            assignment.getId(),
            collegeId,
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

    @Transactional
    public void delete(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceTeacherOwnership(assignment);

        if (submissionRepository.existsByAssignmentIdAndCollegeId(id, collegeId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Assignment has submissions");
        }
        assignmentSectionRepository.deleteByAssignmentIdAndCollegeId(id, collegeId);
        assignmentRepository.delete(assignment);
    }

    @Transactional
    public AssignmentDTO publish(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceTeacherOwnership(assignment);

        if (assignment.getSections().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Assignment must be assigned to at least one section before publishing");
        }
        if (assignment.getDueDate() == null || !assignment.getDueDate().isAfter(Instant.now())) {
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
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Student student = currentUserService.getCurrentStudent();
        if (student.getSection() == null) {
            return List.of();
        }
        List<Assignment> assignments = assignmentRepository.findBySectionIdAndCollegeId(student.getSection().getId(), collegeId)
            .stream()
            .filter(a -> a.getStatus() == Assignment.Status.PUBLISHED)
            .collect(Collectors.toList());
        return assignments.stream()
            .map(assignment -> {
                AssignmentDTO dto = assignmentMapper.toDto(assignment);
                return new AssignmentWithStatusDTO(
                    dto.id(),
                    dto.collegeId(),
                    dto.title(),
                    dto.description(),
                    dto.starterCode(),
                    dto.languageId(),
                    dto.sectionIds(),
                    dto.dueDate(),
                    dto.maxScore(),
                    dto.status(),
                    dto.teacherId(),
                    submissionStatus(assignment.getId(), student.getId(), collegeId)
                );
            })
            .collect(Collectors.toList());
    }

    @Transactional
    public void assignSection(Long assignmentId, Long sectionId) {
        College college = currentUserService.requireCurrentCollege();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(assignmentId, college.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));
        Section section = sectionRepository.findByIdAndCollegeId(sectionId, college.getId())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));

        enforceTeacherOwnership(assignment);
        if (assignment.getStatus() != Assignment.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Sections can only be changed while assignment is DRAFT");
        }
        Teacher teacher = currentUserService.getCurrentTeacher();
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Section is not assigned to you");
        }

        if (!assignmentSectionRepository.existsByAssignmentIdAndSectionId(assignmentId, sectionId)) {
            AssignmentSection link = new AssignmentSection();
            link.setCollege(college);
            link.setAssignment(assignment);
            link.setSection(section);
            link.setAssignedAt(Instant.now());
            assignmentSectionRepository.save(link);
        }
    }

    @Transactional
    public void unassignSection(Long assignmentId, Long sectionId) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Assignment assignment = assignmentRepository.findByIdAndCollegeId(assignmentId, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assignment not found"));

        enforceTeacherOwnership(assignment);
        if (assignment.getStatus() != Assignment.Status.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Sections can only be changed while assignment is DRAFT");
        }

        assignmentSectionRepository.deleteByAssignmentIdAndSectionIdAndCollegeId(assignmentId, sectionId, collegeId);
    }

    private List<AssignmentSection> saveSectionLinks(College college, Assignment assignment, List<Section> sections) {
        List<AssignmentSection> savedLinks = new ArrayList<>();
        Instant now = Instant.now();
        for (Section section : sections) {
            AssignmentSection link = new AssignmentSection();
            link.setCollege(college);
            link.setAssignment(assignment);
            link.setSection(section);
            link.setAssignedAt(now);
            savedLinks.add(assignmentSectionRepository.save(link));
        }
        return savedLinks;
    }

    private void enforceTeacherOwnership(Assignment assignment) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Teacher teacher = currentUserService.getCurrentTeacher();
        if (assignment.getTeacher() == null || !assignment.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Assignment belongs to another teacher");
        }
    }

    private String submissionStatus(Long assignmentId, Long studentId, Long collegeId) {
        return submissionRepository.findFirstByAssignmentIdAndStudentIdAndCollegeIdOrderByIdDesc(
                assignmentId, studentId, collegeId)
            .map(s -> s.getStatus().name())
            .orElse("PENDING");
    }
}
