package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.department.DepartmentCreateRequest;
import com.virtualLaboratory.dto.department.DepartmentDTO;
import com.virtualLaboratory.dto.department.DepartmentUpdateRequest;
import com.virtualLaboratory.dto.department.PublicDepartmentDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.exception.BadRequestException;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class DepartmentService {
    private final DepartmentRepository departmentRepository;
    private final CollegeRepository collegeRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;
    private final CurrentUserService currentUserService;

    public DepartmentService(DepartmentRepository departmentRepository,
                             CollegeRepository collegeRepository,
                             StudentRepository studentRepository,
                             TeacherRepository teacherRepository,
                             CurrentUserService currentUserService) {
        this.departmentRepository = departmentRepository;
        this.collegeRepository = collegeRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDTO> getCollegeDepartments() {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        List<Department> departments = departmentRepository.findByCollegeIdOrderByNameAsc(collegeId);
        if (departments.isEmpty()) {
            return List.of();
        }
        List<Long> departmentIds = departments.stream().map(Department::getId).toList();
        Map<Long, Long> studentCounts = new HashMap<>();
        for (Object[] row : studentRepository.countByDepartmentIdsAndCollegeId(collegeId, departmentIds)) {
            studentCounts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        Map<Long, Long> teacherCounts = new HashMap<>();
        for (Object[] row : teacherRepository.countByDepartmentIdsAndCollegeId(collegeId, departmentIds)) {
            teacherCounts.put((Long) row[0], ((Number) row[1]).longValue());
        }
        return departments.stream()
            .map(d -> toDto(
                d,
                studentCounts.getOrDefault(d.getId(), 0L),
                teacherCounts.getOrDefault(d.getId(), 0L)
            ))
            .toList();
    }

    @Transactional(readOnly = true)
    public List<PublicDepartmentDTO> getPublicActiveDepartments(Long collegeId, String q) {
        College college = collegeRepository.findById(collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("College not found"));
        if (college.getStatus() != College.Status.ACTIVE) {
            throw new ResourceNotFoundException("College not found");
        }
        String search = q != null ? q.trim() : null;
        return departmentRepository.searchActiveByCollegeId(collegeId, search).stream()
            .map(d -> new PublicDepartmentDTO(d.getId(), collegeId, d.getName(), d.getCode()))
            .toList();
    }

    @Transactional
    public DepartmentDTO create(DepartmentCreateRequest request) {
        College college = currentUserService.requireCurrentCollege();
        Long collegeId = college.getId();
        String trimmedName = normalizeName(request.name());
        String normalizedCode = normalizeCode(request.code());

        if (departmentRepository.existsByCollegeIdAndCodeIgnoreCase(collegeId, normalizedCode)) {
            throw new ConflictException("A department with this code already exists in your college");
        }
        if (departmentRepository.existsByCollegeIdAndNameIgnoreCase(collegeId, trimmedName)) {
            throw new ConflictException("A department with this name already exists in your college");
        }

        Department department = new Department();
        department.setCollege(college);
        department.setName(trimmedName);
        department.setCode(normalizedCode);
        department.setActive(true);
        try {
            Department saved = departmentRepository.saveAndFlush(department);
            return toDto(saved, 0L, 0L);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Department name or code conflicts with an existing department", ex);
        }
    }

    @Transactional
    public DepartmentDTO update(Long id, DepartmentUpdateRequest request) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Department department = departmentRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        String trimmedName = normalizeName(request.name());
        String normalizedCode = normalizeCode(request.code());

        if (departmentRepository.existsByCollegeIdAndCodeIgnoreCaseAndIdNot(collegeId, normalizedCode, id)) {
            throw new ConflictException("A department with this code already exists in your college");
        }
        if (departmentRepository.existsByCollegeIdAndNameIgnoreCaseAndIdNot(collegeId, trimmedName, id)) {
            throw new ConflictException("A department with this name already exists in your college");
        }

        department.setName(trimmedName);
        department.setCode(normalizedCode);
        try {
            Department saved = departmentRepository.saveAndFlush(department);
            return toDto(saved, countStudents(id, collegeId), countTeachers(id, collegeId));
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Department name or code conflicts with an existing department", ex);
        }
    }

    @Transactional
    public DepartmentDTO updateStatus(Long id, boolean active) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Department department = departmentRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
        department.setActive(active);
        Department saved = departmentRepository.saveAndFlush(department);
        return toDto(saved, countStudents(id, collegeId), countTeachers(id, collegeId));
    }

    @Transactional
    public void delete(Long id) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Department department = departmentRepository.findLockedByIdAndCollegeId(id, collegeId)
            .orElseThrow(() -> new ResourceNotFoundException("Department not found"));

        if (studentRepository.existsByDepartmentIdAndCollegeId(id, collegeId)
            || teacherRepository.existsByDepartmentIdAndCollegeId(id, collegeId)) {
            throw new ConflictException(
                "Cannot delete department with existing student or teacher records; deactivate it instead");
        }
        departmentRepository.delete(department);
    }

    private long countStudents(Long departmentId, Long collegeId) {
        return studentRepository.countByDepartmentIdsAndCollegeId(collegeId, List.of(departmentId)).stream()
            .findFirst()
            .map(row -> ((Number) row[1]).longValue())
            .orElse(0L);
    }

    private long countTeachers(Long departmentId, Long collegeId) {
        return teacherRepository.countByDepartmentIdsAndCollegeId(collegeId, List.of(departmentId)).stream()
            .findFirst()
            .map(row -> ((Number) row[1]).longValue())
            .orElse(0L);
    }

    private static String normalizeName(String rawName) {
        String trimmed = rawName != null ? rawName.trim() : "";
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Department name is required");
        }
        return trimmed;
    }

    private static String normalizeCode(String rawCode) {
        String trimmed = rawCode != null ? rawCode.trim().toUpperCase(Locale.ROOT) : "";
        if (trimmed.isEmpty()) {
            throw new BadRequestException("Department code is required");
        }
        return trimmed;
    }

    private DepartmentDTO toDto(Department department, long studentCount, long teacherCount) {
        return new DepartmentDTO(
            department.getId(),
            department.getCollege().getId(),
            department.getName(),
            department.getCode(),
            department.isActive(),
            studentCount,
            teacherCount,
            department.getCreatedAt(),
            department.getUpdatedAt()
        );
    }
}
