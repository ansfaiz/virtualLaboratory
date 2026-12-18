package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.analytics.SectionAnalyticsDTO;
import com.virtualLaboratory.dto.batch.BatchDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.mapper.BatchMapper;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Verifies bulk query usage in BatchService.getAll() and AnalyticsService.getSectionAnalytics()
 * scoped by collegeId so per-batch / per-assignment N+1 queries do not occur.
 */
@ExtendWith(MockitoExtension.class)
class BatchAndAnalyticsBulkQueryTest {

    @Mock private BatchRepository batchRepository;
    @Mock private StudentRepository studentRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeacherRepository teacherRepository;
    @Mock private SectionRepository sectionRepository;
    @Mock private ProgrammingLanguageRepository languageRepository;
    @Mock private SubmissionRepository submissionRepository;
    @Mock private AssignmentRepository assignmentRepository;
    @Mock private CollegeRepository collegeRepository;
    @Mock private CollegeRegistrationRequestRepository collegeRegistrationRequestRepository;
    @Mock private DepartmentRepository departmentRepository;
    @Mock private CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    @Mock private CurrentUserService currentUserService;

    @Test
    void batchServiceGetAll_usesSingleBulkStudentCountQuery() {
        College college = new College();
        college.setId(1L);

        Batch b1 = new Batch(1L, college, "2025-A", 2025, LocalDate.of(2025, 1, 1), List.of(), Instant.now(), Instant.now());
        Batch b2 = new Batch(2L, college, "2026-A", 2026, LocalDate.of(2026, 1, 1), List.of(), Instant.now(), Instant.now());

        when(currentUserService.requireCurrentCollegeId()).thenReturn(1L);
        when(batchRepository.findByCollegeId(1L)).thenReturn(List.of(b1, b2));
        when(studentRepository.countByBatchIdsAndCollegeId(1L, List.of(1L, 2L)))
            .thenReturn(List.<Object[]>of(new Object[]{1L, 12L}));
        when(sectionRepository.findSectionIdsByBatchIdsAndCollegeId(1L, List.of(1L, 2L)))
            .thenReturn(List.<Object[]>of(new Object[]{1L, 10L}));

        BatchService service = new BatchService(
            batchRepository, studentRepository, sectionRepository, currentUserService, new BatchMapper()
        );
        List<BatchDTO> result = service.getAll();

        assertEquals(2, result.size());
        assertEquals(12, result.get(0).studentCount());
        assertEquals(1, result.get(0).sectionCount());
        assertEquals(List.of(10L), result.get(0).sectionIds());
        assertEquals(0, result.get(1).studentCount());
        assertEquals(0, result.get(1).sectionCount());
        verify(studentRepository).countByBatchIdsAndCollegeId(1L, List.of(1L, 2L));
        verify(sectionRepository).findSectionIdsByBatchIdsAndCollegeId(1L, List.of(1L, 2L));
        verify(studentRepository, never()).findByBatchIdAndCollegeId(any(), any());
    }

    @Test
    void sectionAnalytics_usesSingleBulkSubmissionQueryAcrossAssignments() {
        College college = new College();
        college.setId(1L);

        User dean = new User();
        dean.setRole(User.Role.DEAN);
        dean.setCollege(college);

        Section section = new Section();
        section.setId(10L);
        section.setCollege(college);

        Student s1 = new Student();
        s1.setId(100L);
        s1.setCollege(college);
        s1.setSection(section);

        ProgrammingLanguage lang = new ProgrammingLanguage();
        lang.setId(5L);

        Assignment a1 = new Assignment();
        a1.setId(20L);
        a1.setCollege(college);
        a1.setStatus(Assignment.Status.PUBLISHED);
        a1.setMaxScore(100);
        a1.setLanguage(lang);

        Assignment a2 = new Assignment();
        a2.setId(21L);
        a2.setCollege(college);
        a2.setStatus(Assignment.Status.PUBLISHED);
        a2.setMaxScore(50);
        a2.setLanguage(lang);

        Submission sub1 = new Submission();
        sub1.setCollege(college);
        sub1.setAssignment(a1);
        sub1.setStudent(s1);
        sub1.setMarks(90);
        sub1.setStatus(Submission.Status.GRADED);

        when(currentUserService.requireCurrentCollegeId()).thenReturn(1L);
        when(sectionRepository.findByIdAndCollegeId(10L, 1L)).thenReturn(Optional.of(section));
        when(currentUserService.getCurrentUser()).thenReturn(dean);
        when(studentRepository.findBySectionIdAndCollegeId(10L, 1L)).thenReturn(List.of(s1));
        when(assignmentRepository.findBySectionIdAndCollegeId(10L, 1L)).thenReturn(List.of(a1, a2));
        when(submissionRepository.findByAssignmentIdInAndStudentSectionIdAndCollegeId(eq(1L), anyCollection(), eq(10L)))
            .thenReturn(List.of(sub1));

        AnalyticsService analyticsService = new AnalyticsService(
            userRepository, teacherRepository, studentRepository, batchRepository,
            sectionRepository, languageRepository, submissionRepository, assignmentRepository,
            collegeRepository, collegeRegistrationRequestRepository,
            departmentRepository, coordinatorAppointmentRepository, currentUserService
        );

        SectionAnalyticsDTO dto = analyticsService.getSectionAnalytics(10L);

        assertEquals(50.0, dto.completionRate());
        verify(submissionRepository).findByAssignmentIdInAndStudentSectionIdAndCollegeId(
            1L, List.of(20L, 21L), 10L);
        verify(submissionRepository, never()).findByAssignmentIdAndCollegeId(any(), any());
    }
}
