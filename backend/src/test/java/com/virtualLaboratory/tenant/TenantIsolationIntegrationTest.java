package com.virtualLaboratory.tenant;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.AssignmentSection;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.AssignmentSectionRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TenantIsolationIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;
    @Autowired private BatchRepository batchRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private ProgrammingLanguageRepository languageRepository;
    @Autowired private AssignmentRepository assignmentRepository;
    @Autowired private AssignmentSectionRepository assignmentSectionRepository;
    @Autowired private SubmissionRepository submissionRepository;

    private User globalAdmin;
    private TenantFixtures colA;
    private TenantFixtures colB;
    private ProgrammingLanguage language;

    private String globalAdminToken;
    private String deanAToken;
    private String teacherAToken;
    private String studentAToken;
    private String deanBToken;
    private String teacherBToken;
    private String studentBToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            globalAdmin = createUser("ti.ga@test.com", "Global Admin", User.Role.GLOBAL_ADMIN, null);

            language = new ProgrammingLanguage();
            language.setName("Python-TI");
            language.setVersion("3.12");
            language.setExtension(".py");
            language.setActive(true);
            language = languageRepository.save(language);

            colA = createCollegeFixtures("College Alpha", "ALPHA", "alpha@edu.org", "a");
            colB = createCollegeFixtures("College Beta", "BETA", "beta@edu.org", "b");
        });

        globalAdminToken = obtainToken("ti.ga@test.com");
        deanAToken = obtainToken("dean.a@test.com");
        teacherAToken = obtainToken("teacher.a@test.com");
        studentAToken = obtainToken("student.a@test.com");
        deanBToken = obtainToken("dean.b@test.com");
        teacherBToken = obtainToken("teacher.b@test.com");
        studentBToken = obtainToken("student.b@test.com");
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            submissionRepository.deleteAll();
            assignmentSectionRepository.deleteAll();
            assignmentRepository.deleteAll();
            studentRepository.deleteAll();
            sectionRepository.deleteAll();
            batchRepository.deleteAll();
            teacherRepository.deleteAll();
            departmentRepository.deleteAll();
            deanAppointmentRepository.deleteAll();
            languageRepository.deleteAll();
            reservationRepository.deleteAll();
            userRepository.findAll().stream()
                .filter(u -> u.getCollege() != null)
                .forEach(userRepository::delete);
            collegeRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    @Test
    void crossCollegeUserAndBatchAccess_isStrictlyBlocked() throws Exception {
        // Dean A cannot read, update, toggle status, reset password, or delete College B users
        mockMvc.perform(get("/api/users")
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].id", hasItem(colA.studentUser.getId().intValue())))
            .andExpect(jsonPath("$.content[*].id", not(hasItem(colB.studentUser.getId().intValue()))));

        mockMvc.perform(get("/api/users/" + colB.studentUser.getId())
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/users/" + colB.studentUser.getId())
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Cross Tenant\"}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/users/" + colB.studentUser.getId() + "/status")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/users/" + colB.studentUser.getId() + "/password")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"newPassword\":\"CrossPass123\"}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/users/" + colB.studentUser.getId())
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNotFound());

        // Cross-college Batch isolation
        mockMvc.perform(get("/api/batches")
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(colA.batch.getId().intValue())))
            .andExpect(jsonPath("$[*].id", not(hasItem(colB.batch.getId().intValue()))));

        mockMvc.perform(get("/api/batches/" + colB.batch.getId())
                .header("Authorization", "Bearer " + studentAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/batches/" + colB.batch.getId())
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Cross Batch\"}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/batches/" + colB.batch.getId())
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNotFound());
    }

    @Test
    void crossCollegeSectionAssignmentSubmissionAndAnalyticsAccess_isStrictlyBlocked() throws Exception {
        // Section isolation
        mockMvc.perform(get("/api/sections/" + colB.section.getId())
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/sections/" + colB.section.getId() + "/students")
                .header("Authorization", "Bearer " + teacherAToken))
            .andExpect(status().isNotFound());

        // Assignment isolation
        mockMvc.perform(get("/api/assignments/" + colB.assignment.getId())
                .header("Authorization", "Bearer " + teacherAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/assignments/" + colB.assignment.getId())
                .header("Authorization", "Bearer " + studentAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/assignments")
                .header("Authorization", "Bearer " + teacherAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "title", "Cross Tenant Assignment",
                    "description", "desc",
                    "languageId", language.getId(),
                    "sectionIds", List.of(colB.section.getId()),
                    "dueDate", Instant.now().plus(2, ChronoUnit.DAYS).toString(),
                    "maxScore", 100
                ))))
            .andExpect(status().isBadRequest());

        // Submission isolation
        mockMvc.perform(get("/api/submissions/" + colB.submission.getId())
                .header("Authorization", "Bearer " + teacherAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/submissions/" + colB.submission.getId())
                .header("Authorization", "Bearer " + studentAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/submissions/" + colB.submission.getId() + "/grade")
                .header("Authorization", "Bearer " + teacherAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":50,\"feedback\":\"hack\"}"))
            .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/submissions")
                .header("Authorization", "Bearer " + studentAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "assignmentId", colB.assignment.getId(),
                    "code", "print(1)",
                    "languageId", language.getId()
                ))))
            .andExpect(status().isNotFound());

        // Analytics isolation
        mockMvc.perform(get("/api/analytics/sections/" + colB.section.getId())
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/analytics/dean")
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.collegeId").value(colA.college.getId()))
            .andExpect(jsonPath("$.collegeName").value("College Alpha"));

        mockMvc.perform(get("/api/analytics/dean")
                .header("Authorization", "Bearer " + deanBToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.collegeId").value(colB.college.getId()))
            .andExpect(jsonPath("$.collegeName").value("College Beta"));
    }

    @Test
    void dec02AndCoordinatorBoundaries_enforcedForGlobalAdminDeanAndAllStage2Roles() throws Exception {
        // GLOBAL_ADMIN receives 403 on all college academic endpoints (DEC-02)
        mockMvc.perform(get("/api/users").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/batches").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sections").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/assignments").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/submissions").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/analytics/dean").header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/analytics/sections/" + colA.section.getId())
                .header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isForbidden());

        // Coordinator-only section writes return 403 for GLOBAL_ADMIN, DEAN, TEACHER, STUDENT in Stage 2
        for (String token : List.of(globalAdminToken, deanAToken, teacherAToken, studentAToken)) {
            mockMvc.perform(post("/api/sections")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(objectMapper.writeValueAsString(Map.of(
                        "name", "Forbidden Sec",
                        "batchId", colA.batch.getId(),
                        "teacherId", colA.teacher.getId()
                    ))))
                .andExpect(status().isForbidden());

            mockMvc.perform(post("/api/sections/" + colA.section.getId() + "/students/" + colA.student.getId())
                    .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        }

        // DEAN cannot grade submissions
        mockMvc.perform(put("/api/submissions/" + colA.submission.getId() + "/grade")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"score\":90,\"feedback\":\"Unauthorized\"}"))
            .andExpect(status().isForbidden());
    }

    private TenantFixtures createCollegeFixtures(String name, String code, String email, String suffix) {
        College col = new College();
        col.setName(name);
        col.setCode(code);
        col.setOfficialEmail(email);
        col.setStatus(College.Status.ACTIVE);
        col.setApprovedBy(globalAdmin);
        col.setApprovedAt(Instant.now());
        col = collegeRepository.save(col);

        Department dept = new Department();
        dept.setCollege(col);
        dept.setName("Department " + suffix);
        dept.setCode("DEPT-" + suffix.toUpperCase());
        dept.setActive(true);
        dept = departmentRepository.save(dept);

        User dean = createUser("dean." + suffix + "@test.com", "Dean " + suffix, User.Role.DEAN, col);
        DeanAppointment da = new DeanAppointment();
        da.setCollege(col);
        da.setUser(dean);
        da.setDesignation("Dean");
        da.setActive(true);
        da.setAppointedBy(globalAdmin);
        da.setAppointedAt(Instant.now());
        deanAppointmentRepository.save(da);

        User teacherUser = createUser("teacher." + suffix + "@test.com", "Teacher " + suffix, User.Role.TEACHER, col);
        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        teacher.setCollege(col);
        teacher.setDepartment(dept);
        teacher.setEmployeeId("EMP-" + suffix.toUpperCase());
        teacher = teacherRepository.save(teacher);

        Batch batch = new Batch();
        batch.setCollege(col);
        batch.setName("Batch-" + suffix);
        batch.setYear(2026);
        batch.setStartDate(LocalDate.of(2026, 1, 1));
        batch = batchRepository.save(batch);

        Section section = new Section();
        section.setCollege(col);
        section.setName("Sec-" + suffix);
        section.setBatch(batch);
        section.setTeacher(teacher);
        section = sectionRepository.save(section);

        User studentUser = createUser("student." + suffix + "@test.com", "Student " + suffix, User.Role.STUDENT, col);
        Student student = new Student();
        student.setUser(studentUser);
        student.setCollege(col);
        student.setDepartment(dept);
        student.setRollNumber("ROLL-" + suffix.toUpperCase());
        student.setBatch(batch);
        student.setSection(section);
        student = studentRepository.save(student);

        Assignment assignment = new Assignment();
        assignment.setCollege(col);
        assignment.setTitle("Lab-" + suffix);
        assignment.setDescription("Solve");
        assignment.setTeacher(teacher);
        assignment.setLanguage(language);
        assignment.setDueDate(Instant.now().plus(5, ChronoUnit.DAYS));
        assignment.setMaxScore(100);
        assignment.setStatus(Assignment.Status.PUBLISHED);
        assignment = assignmentRepository.save(assignment);

        AssignmentSection link = new AssignmentSection();
        link.setCollege(col);
        link.setAssignment(assignment);
        link.setSection(section);
        assignmentSectionRepository.save(link);

        Submission submission = new Submission();
        submission.setCollege(col);
        submission.setAssignment(assignment);
        submission.setStudent(student);
        submission.setCode("print('ok')");
        submission.setSubmitAt(Instant.now());
        submission.setStatus(Submission.Status.SUBMITTED);
        submission = submissionRepository.save(submission);

        return new TenantFixtures(col, dean, teacherUser, teacher, studentUser, student, batch, section, assignment, submission);
    }

    private User createUser(String email, String fullName, User.Role role, College col) {
        User u = new User();
        u.setCollege(col);
        u.setEmail(email);
        u.setFullName(fullName);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setAccountStatus(User.AccountStatus.ACTIVE);
        u.setTokenVersion(0);
        User saved = userRepository.save(u);
        emailReservationService.claimForUser(email, saved.getId(), EmailReservation.Status.ACTIVE_USER);
        return saved;
    }

    private String obtainToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }

    private record TenantFixtures(
        College college,
        User dean,
        User teacherUser,
        Teacher teacher,
        User studentUser,
        Student student,
        Batch batch,
        Section section,
        Assignment assignment,
        Submission submission
    ) {
    }
}
