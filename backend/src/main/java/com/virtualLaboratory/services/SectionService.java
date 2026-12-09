package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.section.SectionCreateRequest;
import com.virtualLaboratory.dto.section.SectionDTO;
import com.virtualLaboratory.dto.section.SectionUpdateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.SectionMapper;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SectionService {
    private final SectionRepository sectionRepository;
    private final BatchRepository batchRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final AssignmentRepository assignmentRepository;
    private final UserMapper userMapper;
    private final SectionMapper sectionMapper;

    public SectionService(SectionRepository sectionRepository,
                          BatchRepository batchRepository,
                          TeacherRepository teacherRepository,
                          StudentRepository studentRepository,
                          AssignmentRepository assignmentRepository,
                          UserMapper userMapper,
                          SectionMapper sectionMapper) {
        this.sectionRepository = sectionRepository;
        this.batchRepository = batchRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.assignmentRepository = assignmentRepository;
        this.userMapper = userMapper;
        this.sectionMapper = sectionMapper;
    }

    @Transactional(readOnly = true)
    public Page<SectionDTO> getAll(Long batchId, Long teacherId, Pageable pageable) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = hasRole(auth, "ROLE_ADMIN");
        boolean isTeacher = hasRole(auth, "ROLE_TEACHER");

        if (!isAdmin && !isTeacher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        if (isTeacher && !isAdmin) {
            Teacher teacher = resolveCurrentTeacher(auth);
            if (teacherId != null && !teacherId.equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to another teacher's sections");
            }
            teacherId = teacher.getId();
        }

        Page<Section> sectionsPage;
        if (batchId != null && teacherId != null) {
            sectionsPage = sectionRepository.findByBatchIdAndTeacherId(batchId, teacherId, pageable);
        } else if (batchId != null) {
            sectionsPage = sectionRepository.findByBatchId(batchId, pageable);
        } else if (teacherId != null) {
            sectionsPage = sectionRepository.findByTeacherId(teacherId, pageable);
        } else {
            sectionsPage = sectionRepository.findAll(pageable);
        }

        List<Long> sectionIds = sectionsPage.getContent().stream().map(Section::getId).toList();
        java.util.Map<Long, Integer> countsBySectionId = new java.util.HashMap<>();
        if (!sectionIds.isEmpty()) {
            for (Object[] row : studentRepository.countBySectionIds(sectionIds)) {
                countsBySectionId.put((Long) row[0], ((Number) row[1]).intValue());
            }
        }

        return sectionsPage.map(section -> toSummaryDto(section, countsBySectionId.getOrDefault(section.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public SectionDTO getById(Long id) {
        Section section = sectionRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
        assertCanAccessSection(section);
        return toDto(section);
    }

    @Transactional
    public SectionDTO create(SectionCreateRequest request) {
        Batch batch = batchRepository.findById(request.batchId())
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        Teacher teacher = teacherRepository.findById(request.teacherId())
            .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));

        Section section = new Section();
        section.setName(request.name());
        section.setBatch(batch);
        section.setTeacher(teacher);
        return toDto(sectionRepository.save(section));
    }

    @Transactional
    public SectionDTO update(Long id, SectionUpdateRequest request) {
        Section section = sectionRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        if (request.name() != null) {
            section.setName(request.name());
        }
        if (request.teacherId() != null) {
            Teacher teacher = teacherRepository.findById(request.teacherId())
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
            section.setTeacher(teacher);
        }
        return toDto(sectionRepository.save(section));
    }

    @Transactional
    public void delete(Long id) {
        Section section = sectionRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        // Remove section from all assignments' section lists (owns the join table)
        List<Assignment> affectedAssignments = assignmentRepository.findBySectionsId(id);
        for (Assignment assignment : affectedAssignments) {
            assignment.getSections().removeIf(s -> s.getId().equals(id));
            assignmentRepository.save(assignment);
        }
        // Unlink students
        List<Student> students = studentRepository.findBySectionId(id);
        for (Student student : students) {
            student.setSection(null);
            studentRepository.save(student);
        }
        sectionRepository.delete(section);
    }

    @Transactional(readOnly = true)
    public List<UserDTO> getStudents(Long id) {
        Section section = sectionRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
        assertCanAccessSection(section);
        return studentRepository.findBySectionId(id).stream()
            .map(this::toUserDto)
            .collect(Collectors.toList());
    }

    private void assertCanAccessSection(Section section) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        boolean isAdmin = hasRole(auth, "ROLE_ADMIN");
        if (isAdmin) {
            return;
        }
        if (!hasRole(auth, "ROLE_TEACHER")) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Teacher teacher = resolveCurrentTeacher(auth);
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this section");
        }
    }

    private boolean hasRole(Authentication auth, String roleAuthority) {
        return auth != null && auth.getAuthorities().stream()
            .anyMatch(a -> a.getAuthority().equals(roleAuthority));
    }

    private Teacher resolveCurrentTeacher(Authentication auth) {
        String username = auth != null ? auth.getName() : null;
        if (username == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        return teacherRepository.findByUserEmail(username)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Teacher profile not found"));
    }

    @Transactional
    public void enrollStudent(Long sectionId, Long studentId) {
        Section section = sectionRepository.findById(sectionId)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        Student student = studentRepository.findById(studentId)
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        if (student.getBatch() != null && section.getBatch() != null
            && !student.getBatch().getId().equals(section.getBatch().getId())) {
            throw new BadRequestException("Student batch does not match section batch");
        }
        if (student.getSection() != null && student.getSection().getId().equals(sectionId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Student already enrolled");
        }
        student.setSection(section);
        studentRepository.save(student);
    }

    @Transactional
    public void unenrollStudent(Long sectionId, Long studentId) {
        Student student = studentRepository.findById(studentId)
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        if (student.getSection() != null && student.getSection().getId().equals(sectionId)) {
            student.setSection(null);
            studentRepository.save(student);
        }
    }

    public SectionDTO toDto(Section section) {
        List<Student> students = studentRepository.findBySectionId(section.getId());
        List<UserDTO> studentDtos = students.stream()
            .map(this::toUserDto)
            .collect(Collectors.toList());
        return sectionMapper.toDto(section, studentDtos);
    }

    private SectionDTO toSummaryDto(Section section, int studentCount) {
        return new SectionDTO(
            section.getId(),
            section.getName(),
            section.getBatch() != null ? section.getBatch().getId() : null,
            section.getTeacher() != null ? section.getTeacher().getId() : null,
            studentCount,
            List.of()
        );
    }

    private UserDTO toUserDto(Student student) {
        Long batchId = student.getBatch() != null ? student.getBatch().getId() : null;
        return userMapper.toDto(student.getUser(), batchId);
    }
}
