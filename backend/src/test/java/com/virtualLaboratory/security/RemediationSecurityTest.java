package com.virtualLaboratory.security;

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
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RemediationSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CollegeRepository collegeRepository;
    @Autowired DeanAppointmentRepository deanAppointmentRepository;
    @Autowired DepartmentRepository departmentRepository;
    @Autowired EmailReservationService emailReservationService;
    @Autowired TeacherRepository teacherRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired BatchRepository batchRepository;
    @Autowired SectionRepository sectionRepository;
    @Autowired ProgrammingLanguageRepository languageRepository;
    @Autowired AssignmentRepository assignmentRepository;
    @Autowired AssignmentSectionRepository assignmentSectionRepository;
    @Autowired SubmissionRepository submissionRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    private User globalAdminUser;
    private College college;
    private Department department;
    private User deanUser;
    private Teacher teacherA;
    private Teacher teacherB;
    private Student studentA;
    private Batch batch;
    private Section sectionA;
    private Section sectionB;
    private Section unassignedSection;
    private ProgrammingLanguage language;
    private Assignment assignmentB;
    private Submission submissionB;

    private String globalAdminToken;
    private String deanToken;
    private String teacherAToken;
    private String teacherBToken;
    private String studentAToken;

    @BeforeEach
    void setUp() throws Exception {
        globalAdminUser = createUser("ga.rem@test.com", "Global Admin Rem", User.Role.GLOBAL_ADMIN, null);

        college = new College();
        college.setName("Rem College");
        college.setCode("REM-1");
        college.setOfficialEmail("rem@college.edu");
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(globalAdminUser);
        college.setApprovedAt(Instant.now());
        college = collegeRepository.save(college);

        department = new Department();
        department.setCollege(college);
        department.setName("Computer Science");
        department.setCode("CSE");
        department.setActive(true);
        department = departmentRepository.save(department);

        deanUser = createUser("dean.rem@test.com", "Dean Rem", User.Role.DEAN, college);
        DeanAppointment da = new DeanAppointment();
        da.setCollege(college);
        da.setUser(deanUser);
        da.setDesignation("Dean");
        da.setActive(true);
        da.setAppointedBy(globalAdminUser);
        da.setAppointedAt(Instant.now());
        deanAppointmentRepository.save(da);

        User teacherAUser = createUser("teachera@test.com", "Teacher A", User.Role.TEACHER, college);
        teacherA = new Teacher();
        teacherA.setUser(teacherAUser);
        teacherA.setCollege(college);
        teacherA.setDepartment(department);
        teacherA.setEmployeeId("EMP-REM-A");
        teacherA = teacherRepository.save(teacherA);

        User teacherBUser = createUser("teacherb@test.com", "Teacher B", User.Role.TEACHER, college);
        teacherB = new Teacher();
        teacherB.setUser(teacherBUser);
        teacherB.setCollege(college);
        teacherB.setDepartment(department);
        teacherB.setEmployeeId("EMP-REM-B");
        teacherB = teacherRepository.save(teacherB);

        batch = new Batch();
        batch.setCollege(college);
        batch.setName("Batch-2026");
        batch.setYear(2026);
        batch.setStartDate(LocalDate.of(2026, 1, 1));
        batch = batchRepository.save(batch);

        sectionA = new Section();
        sectionA.setCollege(college);
        sectionA.setName("SEC-A");
        sectionA.setBatch(batch);
        sectionA.setTeacher(teacherA);
        sectionA = sectionRepository.save(sectionA);

        sectionB = new Section();
        sectionB.setCollege(college);
        sectionB.setName("SEC-B");
        sectionB.setBatch(batch);
        sectionB.setTeacher(teacherB);
        sectionB = sectionRepository.save(sectionB);

        unassignedSection = new Section();
        unassignedSection.setCollege(college);
        unassignedSection.setName("SEC-UNASSIGNED");
        unassignedSection.setBatch(batch);
        unassignedSection.setTeacher(null);
        unassignedSection = sectionRepository.save(unassignedSection);

        User studentUser = createUser("studenta@test.com", "Student A", User.Role.STUDENT, college);
        studentA = new Student();
        studentA.setUser(studentUser);
        studentA.setCollege(college);
        studentA.setDepartment(department);
        studentA.setRollNumber("ROLL-REM-A");
        studentA.setBatch(batch);
        studentA.setSection(sectionB);
        studentA = studentRepository.save(studentA);

        language = new ProgrammingLanguage();
        language.setName("Java-Rem");
        language.setVersion("21");
        language.setExtension("java");
        language.setActive(true);
        language = languageRepository.save(language);

        assignmentB = new Assignment();
        assignmentB.setCollege(college);
        assignmentB.setTitle("Teacher B Draft");
        assignmentB.setDescription("Secret problem");
        assignmentB.setTeacher(teacherB);
        assignmentB.setLanguage(language);
        assignmentB.setDueDate(Instant.now().plus(5, ChronoUnit.DAYS));
        assignmentB.setMaxScore(100);
        assignmentB.setStatus(Assignment.Status.DRAFT);
        assignmentB = assignmentRepository.save(assignmentB);
        linkSection(assignmentB, sectionB);

        submissionB = new Submission();
        submissionB.setCollege(college);
        submissionB.setAssignment(assignmentB);
        submissionB.setStudent(studentA);
        submissionB.setCode("public class SecretSolution {}");
        submissionB.setSubmitAt(Instant.now());
        submissionB.setStatus(Submission.Status.SUBMITTED);
        submissionB = submissionRepository.save(submissionB);

        globalAdminToken = obtainToken("ga.rem@test.com", PASSWORD);
        deanToken = obtainToken("dean.rem@test.com", PASSWORD);
        teacherAToken = obtainToken("teachera@test.com", PASSWORD);
        teacherBToken = obtainToken("teacherb@test.com", PASSWORD);
        studentAToken = obtainToken("studenta@test.com", PASSWORD);
    }

    private void linkSection(Assignment a, Section s) {
        AssignmentSection link = new AssignmentSection();
        link.setCollege(college);
        link.setAssignment(a);
        link.setSection(s);
        AssignmentSection saved = assignmentSectionRepository.save(link);
        a.setAssignmentSections(new java.util.ArrayList<>(a.getAssignmentSections()));
        a.getAssignmentSections().add(saved);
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

    private String obtainToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        Map<?, ?> resp = objectMapper.readValue(result.getResponse().getContentAsString(), Map.class);
        return (String) resp.get("token");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    @Test
    void teacherA_getSectionsWithBatchId_returnsOnlyOwnSections() throws Exception {
        mockMvc.perform(get("/api/sections")
                .param("batchId", batch.getId().toString())
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].id", hasItem(sectionA.getId().intValue())))
            .andExpect(jsonPath("$.content[*].id", not(hasItem(sectionB.getId().intValue()))));
    }

    @Test
    void teacherA_getSectionsWithTeacherBId_returns403() throws Exception {
        mockMvc.perform(get("/api/sections")
                .param("teacherId", teacherB.getId().toString())
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void teacherA_getOtherTeacherSectionById_returns403() throws Exception {
        mockMvc.perform(get("/api/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void teacherA_getOtherTeacherAssignmentDraft_returns403() throws Exception {
        mockMvc.perform(get("/api/assignments/" + assignmentB.getId())
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void teacherA_getOtherTeacherSubmissionCode_returns403() throws Exception {
        mockMvc.perform(get("/api/submissions/" + submissionB.getId())
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void teacherB_getOwnSubmission_returns200() throws Exception {
        mockMvc.perform(get("/api/submissions/" + submissionB.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("public class SecretSolution {}"));
    }

    @Test
    void teacherA_createAssignmentForUnassignedSection_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "title", "Unauthorized",
            "description", "desc",
            "languageId", language.getId(),
            "sectionIds", List.of(unassignedSection.getId()),
            "dueDate", Instant.now().plus(2, ChronoUnit.DAYS).toString(),
            "maxScore", 100
        ));
        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(teacherAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isForbidden());
    }

    @Test
    void exceptionHandling_malformedInvalidMethodMediaType() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{bad-json"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error").exists());

        mockMvc.perform(get("/api/users/abc")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/auth/login")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.TEXT_PLAIN)
                .content("hello"))
            .andExpect(status().isUnsupportedMediaType());
    }

    @Test
    void changeMyPassword_andDeanResetPassword_invalidateOldTokens() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "currentPassword", PASSWORD,
            "newPassword", "NewSecure1234"
        ));
        mockMvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
            .andExpect(status().isUnauthorized());

        String newToken = obtainToken("studenta@test.com", "NewSecure1234");
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(newToken)))
            .andExpect(status().isOk());

        mockMvc.perform(put("/api/users/" + studentA.getId() + "/password")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("newPassword", "ResetPass1234"))))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(newToken)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void lastActiveGlobalAdminProtection_blocksSelfAndLastDeactivation() throws Exception {
        String deactivateBody = objectMapper.writeValueAsString(Map.of("active", false));
        mockMvc.perform(put("/api/admin/global-admins/" + globalAdminUser.getId() + "/status")
                .header("Authorization", bearer(globalAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
            .andExpect(status().isConflict());

        User secondAdmin = createUser("ga2.rem@test.com", "GA Two", User.Role.GLOBAL_ADMIN, null);
        String secondAdminToken = obtainToken("ga2.rem@test.com", PASSWORD);

        mockMvc.perform(put("/api/admin/global-admins/" + globalAdminUser.getId() + "/status")
                .header("Authorization", bearer(secondAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
            .andExpect(status().isOk());

        mockMvc.perform(put("/api/admin/global-admins/" + secondAdmin.getId() + "/status")
                .header("Authorization", bearer(secondAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
            .andExpect(status().isConflict());
    }

    @Test
    void dean_canDeactivateAndReactivateCollegeStudent_andDeactivationBlocksTokenAndLogin() throws Exception {
        String deactivateBody = objectMapper.writeValueAsString(Map.of("active", false));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/status")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false))
            .andExpect(jsonPath("$.accountStatus").value("INACTIVE"));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "studenta@test.com", "password", PASSWORD))))
            .andExpect(status().isUnauthorized());

        String reactivateBody = objectMapper.writeValueAsString(Map.of("active", true));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/status")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(reactivateBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(true))
            .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));
    }

    @Test
    void dean_cannotModifyAnotherDeanOrGlobalAdmin() throws Exception {
        User otherDean = createUser("other.dean@test.com", "Other Dean", User.Role.DEAN, college);
        String deactivateBody = objectMapper.writeValueAsString(Map.of("active", false));
        mockMvc.perform(put("/api/users/" + otherDean.getId() + "/status")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
            .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/users/" + deanUser.getId())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isConflict());
    }

    @Test
    void globalAdminAndDean_blockedFromTeacherOnlyAssignmentAndAnalyticsEndpoints() throws Exception {
        String assignmentBody = objectMapper.writeValueAsString(Map.of(
            "title", "Blocked Attempt",
            "description", "desc",
            "languageId", language.getId(),
            "sectionIds", List.of(sectionA.getId()),
            "dueDate", Instant.now().plus(3, ChronoUnit.DAYS).toString(),
            "maxScore", 100
        ));
        for (String token : List.of(globalAdminToken, deanToken)) {
            mockMvc.perform(post("/api/assignments")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(assignmentBody))
                .andExpect(status().isForbidden());

            mockMvc.perform(get("/api/analytics/teacher")
                    .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        }

        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(teacherAToken)))
            .andExpect(status().isOk());
    }

    @Test
    void delete_withDependentRecords_returns409_andCleanUserDeletesWithReservationRelease() throws Exception {
        mockMvc.perform(delete("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isConflict());

        mockMvc.perform(delete("/api/users/" + teacherB.getId())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isConflict());

        User cleanStudentUser = createUser("clean.student@test.com", "Clean Student", User.Role.STUDENT, college);
        Student cleanStudent = new Student();
        cleanStudent.setUser(cleanStudentUser);
        cleanStudent.setCollege(college);
        cleanStudent.setDepartment(department);
        cleanStudent.setRollNumber("ROLL-REM-CLEAN");
        studentRepository.save(cleanStudent);

        mockMvc.perform(delete("/api/users/" + cleanStudentUser.getId())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isNoContent());
    }

    @Test
    void updateMyProfile_swapsEmailReservation_invalidatesOldToken_andRejectsDuplicates() throws Exception {
        String dupBody = objectMapper.writeValueAsString(Map.of(
            "name", "Student A Updated",
            "email", "teachera@test.com"
        ));
        mockMvc.perform(put("/api/users/me")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(dupBody))
            .andExpect(status().isConflict());

        String updateBody = objectMapper.writeValueAsString(Map.of(
            "name", "Student A New Name",
            "email", "studenta.new@test.com",
            "role", "GLOBAL_ADMIN",
            "active", false
        ));
        mockMvc.perform(put("/api/users/me")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(updateBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Student A New Name"))
            .andExpect(jsonPath("$.email").value("studenta.new@test.com"))
            .andExpect(jsonPath("$.role").value("STUDENT"))
            .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
            .andExpect(status().isUnauthorized());

        String newToken = obtainToken("studenta.new@test.com", PASSWORD);
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(newToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Student A New Name"));
    }

    @Test
    void submitAfterDueDate_returns409_andResubmitProtection() throws Exception {
        Assignment expired = new Assignment();
        expired.setCollege(college);
        expired.setTitle("Expired Assignment");
        expired.setDescription("Past due");
        expired.setTeacher(teacherB);
        expired.setLanguage(language);
        expired.setDueDate(Instant.now().minus(5, ChronoUnit.MINUTES));
        expired.setMaxScore(100);
        expired.setStatus(Assignment.Status.PUBLISHED);
        expired = assignmentRepository.save(expired);
        linkSection(expired, sectionB);

        String body = objectMapper.writeValueAsString(Map.of(
            "assignmentId", expired.getId(),
            "code", "class Main {}",
            "languageId", language.getId()
        ));
        mockMvc.perform(post("/api/submissions")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isConflict());

        Assignment published = new Assignment();
        published.setCollege(college);
        published.setTitle("Active Assignment");
        published.setDescription("Open");
        published.setTeacher(teacherB);
        published.setLanguage(language);
        published.setDueDate(Instant.now().plus(2, ChronoUnit.DAYS));
        published.setMaxScore(50);
        published.setStatus(Assignment.Status.PUBLISHED);
        published = assignmentRepository.save(published);
        linkSection(published, sectionB);

        String firstSubmit = objectMapper.writeValueAsString(Map.of(
            "assignmentId", published.getId(),
            "code", "class V1 {}",
            "languageId", language.getId()
        ));
        MvcResult createdResult = mockMvc.perform(post("/api/submissions")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(firstSubmit))
            .andExpect(status().isCreated())
            .andReturn();
        Long submissionId = ((Number) objectMapper.readValue(
            createdResult.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        mockMvc.perform(put("/api/submissions/" + submissionId + "/grade")
                .header("Authorization", bearer(teacherBToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("score", 45, "feedback", "Well done"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("GRADED"));

        mockMvc.perform(post("/api/submissions")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(firstSubmit))
            .andExpect(status().isConflict());
    }

    @Test
    void analytics_normalizesPercentagesAndRespectsFilters() throws Exception {
        Assignment a1 = new Assignment();
        a1.setCollege(college);
        a1.setTitle("Norm Test");
        a1.setDescription("desc");
        a1.setTeacher(teacherB);
        a1.setLanguage(language);
        a1.setDueDate(Instant.now().plus(2, ChronoUnit.DAYS));
        a1.setMaxScore(50);
        a1.setStatus(Assignment.Status.PUBLISHED);
        a1 = assignmentRepository.save(a1);
        linkSection(a1, sectionB);

        Submission graded = new Submission();
        graded.setCollege(college);
        graded.setAssignment(a1);
        graded.setStudent(studentA);
        graded.setCode("code");
        graded.setSubmitAt(Instant.now());
        graded.setMarks(45);
        graded.setStatus(Submission.Status.GRADED);
        submissionRepository.save(graded);

        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.assignmentCount").value(2))
            .andExpect(jsonPath("$.avgScore").value(90.0))
            .andExpect(jsonPath("$.scoreDistribution", hasSize(5)))
            .andExpect(jsonPath("$.scoreDistribution[4]").value(1));

        mockMvc.perform(get("/api/analytics/student")
                .header("Authorization", bearer(studentAToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.avgScore").value(90.0))
            .andExpect(jsonPath("$.streak").value(nullValue()))
            .andExpect(jsonPath("$.rank").value(nullValue()));

        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scoreHistogram[4].bucket").value("81-100%"))
            .andExpect(jsonPath("$.scoreHistogram[4].count").value(1));
    }

    @Test
    void paginationAndFilters_workTogetherAtDatabaseLevel() throws Exception {
        mockMvc.perform(get("/api/users")
                .param("role", "STUDENT")
                .param("batchId", batch.getId().toString())
                .param("sort", "id,desc")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].id", hasItem(studentA.getId().intValue())));

        mockMvc.perform(get("/api/users")
                .param("role", "TEACHER")
                .param("batchId", batch.getId().toString())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/sections")
                .param("batchId", batch.getId().toString())
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[?(@.id==" + sectionB.getId() + ")].studentCount", hasItem(1)));
    }

    @Test
    void assignAndUnassignSection_allowedOnDraft_rejectedOnPublished() throws Exception {
        Section extraSection = new Section();
        extraSection.setCollege(college);
        extraSection.setName("SEC-B2");
        extraSection.setBatch(batch);
        extraSection.setTeacher(teacherB);
        extraSection = sectionRepository.save(extraSection);

        mockMvc.perform(post("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isNoContent());

        mockMvc.perform(put("/api/assignments/" + assignmentB.getId() + "/publish")
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isConflict());
    }

    @Test
    void sectionCompletionRate_usesUniquePairsAndCapsAt100() throws Exception {
        User student2User = createUser("studentb2@test.com", "Student B2", User.Role.STUDENT, college);
        Student student2 = new Student();
        student2.setUser(student2User);
        student2.setCollege(college);
        student2.setDepartment(department);
        student2.setRollNumber("ROLL-REM-B2");
        student2.setBatch(batch);
        student2.setSection(sectionB);
        student2 = studentRepository.save(student2);

        Assignment published = new Assignment();
        published.setCollege(college);
        published.setTitle("Completion Rate Test");
        published.setDescription("desc");
        published.setTeacher(teacherB);
        published.setLanguage(language);
        published.setDueDate(Instant.now().plus(2, ChronoUnit.DAYS));
        published.setMaxScore(100);
        published.setStatus(Assignment.Status.PUBLISHED);
        published = assignmentRepository.save(published);
        linkSection(published, sectionB);

        Submission s1Sub = new Submission();
        s1Sub.setCollege(college);
        s1Sub.setAssignment(published);
        s1Sub.setStudent(studentA);
        s1Sub.setCode("v1");
        s1Sub.setSubmitAt(Instant.now());
        s1Sub.setStatus(Submission.Status.SUBMITTED);
        submissionRepository.save(s1Sub);

        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completionRate").value(50.0));

        Submission s2Sub = new Submission();
        s2Sub.setCollege(college);
        s2Sub.setAssignment(published);
        s2Sub.setStudent(student2);
        s2Sub.setCode("s2");
        s2Sub.setSubmitAt(Instant.now());
        s2Sub.setStatus(Submission.Status.SUBMITTED);
        submissionRepository.save(s2Sub);

        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.completionRate").value(100.0));
    }

    @Test
    void updateUserEmail_nullEmptyWhitespaceInvalidDuplicateAndValid() throws Exception {
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Renamed Student\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Renamed Student"))
            .andExpect(jsonPath("$.email").value("studenta@test.com"));

        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"\"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"   \"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\"}"))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"teachera@test.com\"}"))
            .andExpect(status().isConflict());

        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"studenta.updated@test.com\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("studenta.updated@test.com"));
    }

    @Test
    void getAllBatches_returnsAccurateCountsAndSectionIds() throws Exception {
        mockMvc.perform(get("/api/batches")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.id==" + batch.getId() + ")].studentCount", hasItem(1)))
            .andExpect(jsonPath("$[?(@.id==" + batch.getId() + ")].sectionCount", hasItem(3)));
    }
}
