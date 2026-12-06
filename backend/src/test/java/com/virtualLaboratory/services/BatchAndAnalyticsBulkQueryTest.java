package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.analytics.SectionAnalyticsDTO;
import com.virtualLaboratory.dto.batch.BatchDTO;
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
 * Verifies N11 bulk query usage in BatchService.getAll() and AnalyticsService.getSectionAnalytics()
 * so per-batch / per-assignment N+1 queries do not occur.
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
    @Mock private CurrentUserService currentUserService;

    @Test
    void batchServiceGetAll_usesSingleBulkStudentCountQuery() {
        Batch b1 = new Batch(1L, "2025-A", 2025, LocalDate.of(2025, 1, 1), List.of());
        Batch b2 = new Batch(2L, "2026-A", 2026, LocalDate.of(2026, 1, 1), List.of());

        when(batchRepository.findAll()).thenReturn(List.of(b1, b2));
        when(studentRepository.countByBatchIds(List.of(1L, 2L)))
            .thenReturn(List.<Object[]>of(new Object[]{1L, 12L}));
        when(sectionRepository.findSectionIdsByBatchIds(List.of(1L, 2L)))
            .thenReturn(List.<Object[]>of(new Object[]{1L, 10L}));

        BatchService service = new BatchService(batchRepository, studentRepository, sectionRepository, new BatchMapper());
        List<BatchDTO> result = service.getAll();

        assertEquals(2, result.size());
        assertEquals(12, result.get(0).studentCount());
        assertEquals(1, result.get(0).sectionCount());
        assertEquals(List.of(10L), result.get(0).sectionIds());
        assertEquals(0, result.get(1).studentCount());
        assertEquals(0, result.get(1).sectionCount());
        verify(studentRepository).countByBatchIds(List.of(1L, 2L));
        verify(sectionRepository).findSectionIdsByBatchIds(List.of(1L, 2L));
        verify(studentRepository, never()).findByBatchId(any());
    }

    @Test
    void sectionAnalytics_usesSingleBulkSubmissionQueryAcrossAssignments() {
        User admin = new User();
        admin.setRole(User.Role.ADMIN);

        Section section = new Section();
        section.setId(10L);

        Student s1 = new Student();
        s1.setId(100L);
        s1.setSection(section);

        ProgrammingLanguage lang = new ProgrammingLanguage();
        lang.setId(5L);

        Assignment a1 = new Assignment();
        a1.setId(20L);
        a1.setStatus(Assignment.Status.PUBLISHED);
        a1.setMaxScore(100);
        a1.setLanguage(lang);

        Assignment a2 = new Assignment();
        a2.setId(21L);
        a2.setStatus(Assignment.Status.PUBLISHED);
        a2.setMaxScore(50);
        a2.setLanguage(lang);

        Submission sub1 = new Submission();
        sub1.setAssignment(a1);
        sub1.setStudent(s1);
        sub1.setMarks(90);
        sub1.setStatus(Submission.Status.GRADED);

        when(sectionRepository.findById(10L)).thenReturn(Optional.of(section));
        when(currentUserService.getCurrentUser()).thenReturn(admin);
        when(studentRepository.findBySectionId(10L)).thenReturn(List.of(s1));
        when(assignmentRepository.findBySectionsId(10L)).thenReturn(List.of(a1, a2));
        when(submissionRepository.findByAssignmentIdInAndStudentSectionId(anyCollection(), eq(10L)))
            .thenReturn(List.of(sub1));

        AnalyticsService analyticsService = new AnalyticsService(
            userRepository, teacherRepository, studentRepository, batchRepository,
            sectionRepository, languageRepository, submissionRepository, assignmentRepository, currentUserService
        );

        SectionAnalyticsDTO dto = analyticsService.getSectionAnalytics(10L);

        assertEquals(50.0, dto.completionRate());
        verify(submissionRepository).findByAssignmentIdInAndStudentSectionId(List.of(20L, 21L), 10L);
        verify(submissionRepository, never()).findByAssignmentId(any());
    }
}
