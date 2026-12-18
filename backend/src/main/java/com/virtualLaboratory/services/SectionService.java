package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.section.SectionCreateRequest;
import com.virtualLaboratory.dto.section.SectionDTO;
import com.virtualLaboratory.dto.section.SectionUpdateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.mapper.SectionMapper;
import com.virtualLaboratory.mapper.UserMapper;
import com.virtualLaboratory.repository.AssignmentSectionRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SectionService {
    private final SectionRepository sectionRepository;
    private final BatchRepository batchRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final AssignmentSectionRepository assignmentSectionRepository;
    private final CurrentUserService currentUserService;
    private final UserMapper userMapper;
    private final SectionMapper sectionMapper;

    public SectionService(SectionRepository sectionRepository,
                          BatchRepository batchRepository,
                          TeacherRepository teacherRepository,
                          StudentRepository studentRepository,
                          AssignmentSectionRepository assignmentSectionRepository,
                          CurrentUserService currentUserService,
                          UserMapper userMapper,
                          SectionMapper sectionMapper) {
        this.sectionRepository = sectionRepository;
        this.batchRepository = batchRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.assignmentSectionRepository = assignmentSectionRepository;
        this.currentUserService = currentUserService;
        this.userMapper = userMapper;
        this.sectionMapper = sectionMapper;
    }

    @Transactional(readOnly = true)
    public Page<SectionDTO> getAll(Long batchId, Long teacherId, Pageable pageable) {
        User currentUser = currentUserService.getCurrentUser();
        Long collegeId = currentUserService.requireCurrentCollegeId();

        boolean isDean = currentUser.getRole() == User.Role.DEAN;
        boolean isTeacher = currentUser.getRole() == User.Role.TEACHER;
        if (!isDean && !isTeacher) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        if (isTeacher) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            if (teacherId != null && !teacherId.equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to another teacher's sections");
            }
            teacherId = teacher.getId();
        }

        Page<Section> sectionsPage;
        if (batchId != null && teacherId != null) {
            sectionsPage = sectionRepository.findByCollegeIdAndBatchIdAndTeacherId(collegeId, batchId, teacherId, pageable);
        } else if (batchId != null) {
            sectionsPage = sectionRepository.findByCollegeIdAndBatchId(collegeId, batchId, pageable);
        } else if (teacherId != null) {
            sectionsPage = sectionRepository.findByCollegeIdAndTeacherId(collegeId, teacherId, pageable);
        } else {
            sectionsPage = sectionRepository.findByCollegeId(collegeId, pageable);
        }

        List<Long> sectionIds = sectionsPage.getContent().stream().map(Section::getId).toList();
        Map<Long, Integer> countsBySectionId = new HashMap<>();
        if (!sectionIds.isEmpty()) {
            for (Object[] row : studentRepository.countBySectionIdsAndCollegeId(collegeId, sectionIds)) {
                countsBySectionId.put((Long) row[0], ((Number) row[1]).intValue());
            }
        }

        return sectionsPage.map(section -> toSummaryDto(section, countsBySectionId.getOrDefault(section.getId(), 0)));
    }

    @Transactional(readOnly = true)
    public SectionDTO getById(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
        assertCanAccessSection(section);
        return toDto(section, collegeId);
    }

    @Transactional
    public SectionDTO create(SectionCreateRequest request) {
        assertSectionWritesEnabled();
        College college = currentUserService.requireCurrentCollege();
        Batch batch = batchRepository.findByIdAndCollegeId(request.batchId(), college.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Batch not found"));
        Teacher teacher = teacherRepository.findByIdAndCollegeId(request.teacherId(), college.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));

        Section section = new Section();
        section.setCollege(college);
        section.setName(request.name().trim());
        section.setBatch(batch);
        section.setTeacher(teacher);
        return toDto(sectionRepository.save(section), college.getId());
    }

    @Transactional
    public SectionDTO update(Long id, SectionUpdateRequest request) {
        assertSectionWritesEnabled();
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        if (request.name() != null) {
            section.setName(request.name().trim());
        }
        if (request.teacherId() != null) {
            Teacher teacher = teacherRepository.findByIdAndCollegeId(request.teacherId(), collegeId)
                .orElseThrow(() -> new ResourceNotFoundException("Teacher not found"));
            section.setTeacher(teacher);
        }
        return toDto(sectionRepository.save(section), collegeId);
    }

    @Transactional
    public void delete(Long id) {
        assertSectionWritesEnabled();
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        if (assignmentSectionRepository.existsBySectionIdAndCollegeId(id, collegeId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Section is referenced by assignments");
        }
        if (!studentRepository.findBySectionIdAndCollegeId(id, collegeId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Section has enrolled students");
        }
        sectionRepository.delete(section);
    }

    @Transactional(readOnly = true)
    public List<UserDTO> getStudents(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
        assertCanAccessSection(section);
        return studentRepository.findBySectionIdAndCollegeId(id, collegeId).stream()
            .map(this::toUserDto)
            .collect(Collectors.toList());
    }

    @Transactional
    public void enrollStudent(Long sectionId, Long studentId) {
        assertSectionWritesEnabled();
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        Student student = studentRepository.findByIdAndCollegeId(studentId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        if (student.getBatch() == null || section.getBatch() == null
            || !student.getBatch().getId().equals(section.getBatch().getId())) {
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
        assertSectionWritesEnabled();
        Long collegeId = currentUserService.requireCurrentCollegeId();
        sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Section not found"));
        Student student = studentRepository.findByIdAndCollegeId(studentId, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Student not found"));
        if (student.getSection() != null && student.getSection().getId().equals(sectionId)) {
            student.setSection(null);
            studentRepository.save(student);
        }
    }

    private static void assertSectionWritesEnabled() {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Section management opens in Stage 4 with Batch-scoped subject allocations"
        );
    }

    private void assertCanAccessSection(Section section) {
        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.DEAN) {
            return;
        }
        if (currentUser.getRole() != User.Role.TEACHER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }
        Teacher teacher = currentUserService.getCurrentTeacher();
        if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied to this section");
        }
    }

    private SectionDTO toDto(Section section, Long collegeId) {
        List<Student> students = studentRepository.findBySectionIdAndCollegeId(section.getId(), collegeId);
        List<UserDTO> studentDtos = students.stream()
            .map(this::toUserDto)
            .collect(Collectors.toList());
        return sectionMapper.toDto(section, studentDtos);
    }

    private SectionDTO toSummaryDto(Section section, int studentCount) {
        return new SectionDTO(
            section.getId(),
            section.getCollege() != null ? section.getCollege().getId() : null,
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
