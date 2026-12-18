package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.analytics.DeanAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.GlobalAdminAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.SectionAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.StudentAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.TeacherAnalyticsDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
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
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {
    private final UserRepository userRepository;
    private final TeacherRepository teacherRepository;
    private final StudentRepository studentRepository;
    private final BatchRepository batchRepository;
    private final SectionRepository sectionRepository;
    private final ProgrammingLanguageRepository languageRepository;
    private final SubmissionRepository submissionRepository;
    private final AssignmentRepository assignmentRepository;
    private final CollegeRepository collegeRepository;
    private final CollegeRegistrationRequestRepository collegeRegistrationRequestRepository;
    private final DepartmentRepository departmentRepository;
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    private final CurrentUserService currentUserService;

    public AnalyticsService(UserRepository userRepository,
                            TeacherRepository teacherRepository,
                            StudentRepository studentRepository,
                            BatchRepository batchRepository,
                            SectionRepository sectionRepository,
                            ProgrammingLanguageRepository languageRepository,
                            SubmissionRepository submissionRepository,
                            AssignmentRepository assignmentRepository,
                            CollegeRepository collegeRepository,
                            CollegeRegistrationRequestRepository collegeRegistrationRequestRepository,
                            DepartmentRepository departmentRepository,
                            CoordinatorAppointmentRepository coordinatorAppointmentRepository,
                            CurrentUserService currentUserService) {
        this.userRepository = userRepository;
        this.teacherRepository = teacherRepository;
        this.studentRepository = studentRepository;
        this.batchRepository = batchRepository;
        this.sectionRepository = sectionRepository;
        this.languageRepository = languageRepository;
        this.submissionRepository = submissionRepository;
        this.assignmentRepository = assignmentRepository;
        this.collegeRepository = collegeRepository;
        this.collegeRegistrationRequestRepository = collegeRegistrationRequestRepository;
        this.departmentRepository = departmentRepository;
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional(readOnly = true)
    public GlobalAdminAnalyticsDTO getGlobalAdminAnalytics() {
        return new GlobalAdminAnalyticsDTO(
            collegeRepository.count(),
            collegeRepository.countByStatus(College.Status.ACTIVE),
            collegeRepository.countByStatus(College.Status.SUSPENDED),
            collegeRegistrationRequestRepository.countByStatus(CollegeRegistrationRequest.Status.PENDING),
            userRepository.countByRole(User.Role.GLOBAL_ADMIN),
            userRepository.countByRole(User.Role.DEAN),
            userRepository.countByRole(User.Role.TEACHER),
            userRepository.countByRole(User.Role.STUDENT),
            languageRepository.count()
        );
    }

    @Transactional(readOnly = true)
    public DeanAnalyticsDTO getDeanAnalytics() {
        College college = currentUserService.requireCurrentCollege();
        Long collegeId = college.getId();
        long pendingRegistrations = userRepository.countByCollegeIdAndRoleInAndAccountStatus(
            collegeId,
            List.of(User.Role.TEACHER, User.Role.STUDENT),
            User.AccountStatus.PENDING_APPROVAL
        );
        return new DeanAnalyticsDTO(
            collegeId,
            college.getName(),
            userRepository.countByCollegeId(collegeId),
            teacherRepository.countByCollegeId(collegeId),
            studentRepository.countByCollegeId(collegeId),
            batchRepository.countByCollegeId(collegeId),
            sectionRepository.countByCollegeId(collegeId),
            submissionRepository.countByCollegeId(collegeId),
            pendingRegistrations,
            departmentRepository.countByCollegeId(collegeId),
            coordinatorAppointmentRepository.countByCollegeIdAndActiveTrue(collegeId)
        );
    }

    @Transactional(readOnly = true)
    public TeacherAnalyticsDTO getTeacherAnalytics(Long sectionId) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Teacher teacher = currentUserService.getCurrentTeacher();
        if (sectionId != null) {
            Section section = sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));
            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot access analytics for another teacher's section");
            }
        }
        List<Assignment> assignments = assignmentRepository.findByTeacherIdAndCollegeId(teacher.getId(), collegeId);
        if (sectionId != null) {
            assignments = assignments.stream()
                .filter(a -> a.getSections().stream().anyMatch(s -> s.getId().equals(sectionId)))
                .collect(Collectors.toList());
        }
        List<Submission> submissions = submissionRepository.findByAssignmentTeacherIdAndCollegeId(teacher.getId(), collegeId);
        if (sectionId != null) {
            submissions = submissions.stream()
                .filter(submission -> submission.getStudent() != null
                    && submission.getStudent().getSection() != null
                    && submission.getStudent().getSection().getId().equals(sectionId))
                .collect(Collectors.toList());
        }
        long pending = submissions.stream().filter(sub -> sub.getStatus() == Submission.Status.SUBMITTED).count();
        Double avgScore = computeAveragePercentage(submissions);
        List<Integer> scoreDistribution = buildPercentageBucketCounts(submissions);
        return new TeacherAnalyticsDTO(
            assignments.size(),
            submissions.size(),
            pending,
            avgScore,
            scoreDistribution
        );
    }

    @Transactional(readOnly = true)
    public StudentAnalyticsDTO getStudentAnalytics() {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Student student = currentUserService.getCurrentStudent();
        List<Assignment> publishedAssignments = student.getSection() == null
            ? List.of()
            : assignmentRepository.findBySectionIdAndCollegeId(student.getSection().getId(), collegeId).stream()
                .filter(a -> a.getStatus() == Assignment.Status.PUBLISHED)
                .collect(Collectors.toList());
        List<Submission> submissions = submissionRepository.findByStudentIdAndCollegeId(student.getId(), collegeId);
        Set<Long> submittedAssignmentIds = submissions.stream()
            .filter(sub -> sub.getAssignment() != null)
            .map(sub -> sub.getAssignment().getId())
            .collect(Collectors.toSet());
        long submitted = submissions.stream().filter(sub -> sub.getStatus() == Submission.Status.SUBMITTED).count();
        long graded = submissions.stream().filter(sub -> sub.getStatus() == Submission.Status.GRADED).count();
        long pending = publishedAssignments.stream()
            .filter(a -> !submittedAssignmentIds.contains(a.getId()))
            .count();
        Double avgScore = computeAveragePercentage(submissions);
        return new StudentAnalyticsDTO(pending, submitted, graded, avgScore, null, null);
    }

    @Transactional(readOnly = true)
    public SectionAnalyticsDTO getSectionAnalytics(Long sectionId) {
        Long collegeId = currentUserService.requireCurrentCollegeId();
        Section section = sectionRepository.findByIdAndCollegeId(sectionId, collegeId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Section not found"));

        User currentUser = currentUserService.getCurrentUser();
        if (currentUser.getRole() == User.Role.TEACHER) {
            Teacher teacher = currentUserService.getCurrentTeacher();
            if (section.getTeacher() == null || !section.getTeacher().getId().equals(teacher.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Cannot access analytics for another teacher's section");
            }
        } else if (currentUser.getRole() != User.Role.DEAN) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied");
        }

        List<Student> students = studentRepository.findBySectionIdAndCollegeId(sectionId, collegeId);
        List<Assignment> assignments = assignmentRepository.findBySectionIdAndCollegeId(sectionId, collegeId).stream()
            .filter(assignment -> assignment.getStatus() == Assignment.Status.PUBLISHED)
            .collect(Collectors.toList());

        List<Long> assignmentIds = assignments.stream().map(Assignment::getId).toList();
        List<Submission> submissions = assignmentIds.isEmpty()
            ? List.of()
            : submissionRepository.findByAssignmentIdInAndStudentSectionIdAndCollegeId(collegeId, assignmentIds, sectionId);

        Set<Long> sectionStudentIds = students.stream()
            .map(Student::getId)
            .collect(Collectors.toSet());
        Set<Long> publishedAssignmentIds = new HashSet<>(assignmentIds);

        long uniqueCompletedPairs = submissions.stream()
            .filter(submission -> submission.getAssignment() != null && submission.getStudent() != null)
            .filter(submission -> publishedAssignmentIds.contains(submission.getAssignment().getId())
                && sectionStudentIds.contains(submission.getStudent().getId()))
            .map(submission -> submission.getAssignment().getId() + ":" + submission.getStudent().getId())
            .distinct()
            .count();

        Double completionRate = null;
        if (!students.isEmpty() && !assignments.isEmpty()) {
            double rawRate = uniqueCompletedPairs * 100.0 / ((double) students.size() * assignments.size());
            completionRate = Math.min(100.0, rawRate);
        }

        List<Long> topStudentIds = submissions.stream()
            .filter(submission -> submission.getStatus() == Submission.Status.GRADED
                && submission.getStudent() != null
                && normalizedPercentage(submission) != null)
            .collect(Collectors.groupingBy(
                submission -> submission.getStudent().getId(),
                Collectors.averagingDouble(this::normalizedPercentage)
            ))
            .entrySet().stream()
            .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
            .limit(5)
            .map(Map.Entry::getKey)
            .collect(Collectors.toList());

        List<SectionAnalyticsDTO.ScoreHistogramBucket> scoreHistogram = buildScoreHistogram(submissions);

        List<SectionAnalyticsDTO.LanguageUsageStat> languageUsage = submissions.stream()
            .filter(submission -> submission.getAssignment() != null && submission.getAssignment().getLanguage() != null)
            .collect(Collectors.groupingBy(
                submission -> submission.getAssignment().getLanguage().getId(),
                Collectors.counting()
            ))
            .entrySet().stream()
            .map(entry -> new SectionAnalyticsDTO.LanguageUsageStat(entry.getKey(), entry.getValue()))
            .sorted(Comparator.comparing(SectionAnalyticsDTO.LanguageUsageStat::languageId))
            .collect(Collectors.toList());

        return new SectionAnalyticsDTO(sectionId, completionRate, topStudentIds, scoreHistogram, languageUsage);
    }

    private Double computeAveragePercentage(List<Submission> submissions) {
        var stats = submissions.stream()
            .map(this::normalizedPercentage)
            .filter(Objects::nonNull)
            .mapToDouble(Double::doubleValue)
            .average();
        return stats.isPresent() ? stats.getAsDouble() : null;
    }

    private List<Integer> buildPercentageBucketCounts(List<Submission> submissions) {
        int[] counts = new int[5];
        submissions.stream()
            .map(this::normalizedPercentage)
            .filter(Objects::nonNull)
            .forEach(pct -> counts[percentageBucketIndex(pct)]++);
        List<Integer> distribution = new ArrayList<>(5);
        for (int count : counts) {
            distribution.add(count);
        }
        return distribution;
    }

    private List<SectionAnalyticsDTO.ScoreHistogramBucket> buildScoreHistogram(List<Submission> submissions) {
        String[] buckets = {"0-20%", "21-40%", "41-60%", "61-80%", "81-100%"};
        long[] counts = new long[buckets.length];
        submissions.stream()
            .map(this::normalizedPercentage)
            .filter(Objects::nonNull)
            .forEach(pct -> counts[percentageBucketIndex(pct)]++);
        List<SectionAnalyticsDTO.ScoreHistogramBucket> histogram = new ArrayList<>(buckets.length);
        for (int i = 0; i < buckets.length; i++) {
            histogram.add(new SectionAnalyticsDTO.ScoreHistogramBucket(buckets[i], counts[i]));
        }
        return histogram;
    }

    private Double normalizedPercentage(Submission submission) {
        if (submission.getMarks() == null || submission.getAssignment() == null) {
            return null;
        }
        Integer maxScore = submission.getAssignment().getMaxScore();
        if (maxScore == null || maxScore <= 0) {
            return null;
        }
        double pct = (submission.getMarks() * 100.0) / maxScore;
        return Math.max(0.0, Math.min(100.0, pct));
    }

    private int percentageBucketIndex(double percentage) {
        if (percentage <= 20.0) {
            return 0;
        }
        if (percentage <= 40.0) {
            return 1;
        }
        if (percentage <= 60.0) {
            return 2;
        }
        if (percentage <= 80.0) {
            return 3;
        }
        return 4;
    }
}
