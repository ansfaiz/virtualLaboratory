package com.virtualLaboratory.stage1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.exception.UnauthorizedException;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.AuthService;
import com.virtualLaboratory.services.CurrentUserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class Stage1StabilizationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private ProgrammingLanguageRepository languageRepository;
    @Autowired private AssignmentRepository assignmentRepository;
    @Autowired private SubmissionRepository submissionRepository;
    @Autowired private CurrentUserService currentUserService;
    @Autowired private AuthService authService;

    private User adminUser;
    private User teacherUser;
    private User studentUser;
    private Teacher teacher;
    private Student student;
    private Batch batch;
    private Section section;
    private ProgrammingLanguage language;
    private Assignment assignment;
    private Submission submission;
    private String adminToken;
    private String teacherToken;
    private String studentToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            adminUser = createUser("st1.admin@test.com", "St1 Admin", User.Role.ADMIN);
            teacherUser = createUser("st1.teacher@test.com", "St1 Teacher", User.Role.TEACHER);
            studentUser = createUser("st1.student@test.com", "St1 Student", User.Role.STUDENT);

            teacher = new Teacher();
            teacher.setUser(teacherUser);
            teacher = teacherRepository.save(teacher);

            batch = new Batch();
            batch.setName("St1 Batch");
            batch.setYear(2026);
            batch.setStartDate(LocalDate.of(2026, 1, 15));
            batch = batchRepository.save(batch);

            section = new Section();
            section.setName("St1 Sec A");
            section.setBatch(batch);
            section.setTeacher(teacher);
            section = sectionRepository.save(section);

            student = new Student();
            student.setUser(studentUser);
            student.setBatch(batch);
            student.setSection(section);
            student = studentRepository.save(student);

            language = new ProgrammingLanguage();
            language.setName("Java-St1");
            language.setVersion("21");
            language.setExtension(".java");
            language.setActive(true);
            language = languageRepository.save(language);

            assignment = new Assignment();
            assignment.setTitle("St1 Assignment");
            assignment.setDescription("Solve problem");
            assignment.setStarterCode("class Main {}");
            assignment.setTeacher(teacher);
            assignment.setLanguage(language);
            assignment.setSections(List.of(section));
            assignment.setDueDate(Instant.now().plus(3, ChronoUnit.DAYS));
            assignment.setMaxScore(150);
            assignment.setStatus(Assignment.Status.PUBLISHED);
            assignment = assignmentRepository.save(assignment);

            submission = new Submission();
            submission.setAssignment(assignment);
            submission.setStudent(student);
            submission.setCode("class Main { public static void main(String[] a) {} }");
            submission.setSubmitAt(Instant.now());
            submission.setStdout("ok");
            submission.setStderr("");
            submission.setExitCode(0);
            submission.setExecutionMs(15L);
            submission.setStatus(Submission.Status.SUBMITTED);
            submission = submissionRepository.save(submission);
        });

        adminToken = obtainToken("st1.admin@test.com");
        teacherToken = obtainToken("st1.teacher@test.com");
        studentToken = obtainToken("st1.student@test.com");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        transactionTemplate.executeWithoutResult(status -> {
            submissionRepository.deleteAll();
            assignmentRepository.deleteAll();
            studentRepository.deleteAll();
            sectionRepository.deleteAll();
            batchRepository.deleteAll();
            teacherRepository.deleteAll();
            languageRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    @Test
    void st1T02_submissionDtoExposesStudentEmailAndAssignmentMaxScore() throws Exception {
        mockMvc.perform(get("/api/submissions")
                .header("Authorization", "Bearer " + teacherToken)
                .param("assignmentId", String.valueOf(assignment.getId())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].studentEmail").value("st1.student@test.com"))
            .andExpect(jsonPath("$.content[0].assignmentMaxScore").value(150))
            .andExpect(jsonPath("$.content[0].code").value("class Main { public static void main(String[] a) {} }"));
    }

    @Test
    void st1T03_databaseRejectsDuplicateAssignmentStudentSubmission() {
        assertThrows(DataIntegrityViolationException.class, () ->
            transactionTemplate.executeWithoutResult(status -> {
                Submission dup = new Submission();
                dup.setAssignment(assignment);
                dup.setStudent(student);
                dup.setCode("duplicate");
                dup.setSubmitAt(Instant.now());
                dup.setStatus(Submission.Status.SUBMITTED);
                submissionRepository.saveAndFlush(dup);
            })
        );
    }

    @Test
    void st1T04_authMeThrowsTypedExceptionsWhenUnauthenticatedOrUserMissing() {
        SecurityContextHolder.clearContext();
        assertThrows(UnauthorizedException.class, () -> authService.me());

        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("ghost@test.com", null, List.of())
        );
        assertThrows(ResourceNotFoundException.class, () -> authService.me());
        assertThrows(ResourceNotFoundException.class, () -> currentUserService.getCurrentUser());
    }

    @Test
    void st1T07_validationBatchStartDateLanguage404SecurityAndCors() throws Exception {
        // Blank whitespace updates return 400
        mockMvc.perform(put("/api/batches/" + batch.getId())
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"   \"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/sections/" + section.getId())
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"   \"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/assignments/" + assignment.getId())
                .header("Authorization", "Bearer " + teacherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"title\":\"   \",\"description\":\"   \"}"))
            .andExpect(status().isBadRequest());

        // BatchUpdateRequest updates startDate
        mockMvc.perform(put("/api/batches/" + batch.getId())
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"St1 Batch Updated\",\"startDate\":\"2026-02-01\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("St1 Batch Updated"))
            .andExpect(jsonPath("$.startDate").value("2026-02-01"));

        // DELETE missing language returns 404
        mockMvc.perform(delete("/api/languages/999999")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isNotFound());

        // Dead judge0-health route is no longer permitAll -> 401 when unauthenticated
        mockMvc.perform(get("/api/system/judge0-health"))
            .andExpect(status().isUnauthorized());

        // CORS preflight allows PATCH
        mockMvc.perform(options("/api/users/me")
                .header("Origin", "http://localhost:5173")
                .header("Access-Control-Request-Method", "PATCH"))
            .andExpect(status().isOk())
            .andExpect(header().string("Access-Control-Allow-Methods", org.hamcrest.Matchers.containsString("PATCH")));
    }

    private User createUser(String email, String fullName, User.Role role) {
        User u = new User();
        u.setEmail(email);
        u.setUsername(email);
        u.setFullName(fullName);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setActive(true);
        u.setTokenVersion(0);
        return userRepository.save(u);
    }

    private String obtainToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        Map<?, ?> resp = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
        return (String) resp.get("token");
    }
}
