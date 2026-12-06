package com.virtualLaboratory.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Submission;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RemediationSecurityTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired BatchRepository batchRepository;
    @Autowired SectionRepository sectionRepository;
    @Autowired ProgrammingLanguageRepository languageRepository;
    @Autowired AssignmentRepository assignmentRepository;
    @Autowired SubmissionRepository submissionRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    private User adminUser;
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

    private String adminToken;
    private String teacherAToken;
    private String teacherBToken;
    private String studentAToken;

    @BeforeEach
    void setUp() throws Exception {
        adminUser = createUser("admin.rem@test.com", "Admin Rem", User.Role.ADMIN, true);

        User teacherAUser = createUser("teachera@test.com", "Teacher A", User.Role.TEACHER, true);
        teacherA = new Teacher();
        teacherA.setUser(teacherAUser);
        teacherA = teacherRepository.save(teacherA);

        User teacherBUser = createUser("teacherb@test.com", "Teacher B", User.Role.TEACHER, true);
        teacherB = new Teacher();
        teacherB.setUser(teacherBUser);
        teacherB = teacherRepository.save(teacherB);

        batch = new Batch();
        batch.setName("Batch-2026");
        batch.setYear(2026);
        batch.setStartDate(LocalDate.of(2026, 1, 1));
        batch = batchRepository.save(batch);

        sectionA = new Section();
        sectionA.setName("SEC-A");
        sectionA.setBatch(batch);
        sectionA.setTeacher(teacherA);
        sectionA = sectionRepository.save(sectionA);

        sectionB = new Section();
        sectionB.setName("SEC-B");
        sectionB.setBatch(batch);
        sectionB.setTeacher(teacherB);
        sectionB = sectionRepository.save(sectionB);

        unassignedSection = new Section();
        unassignedSection.setName("SEC-UNASSIGNED");
        unassignedSection.setBatch(batch);
        unassignedSection.setTeacher(null);
        unassignedSection = sectionRepository.save(unassignedSection);

        User studentUser = createUser("studenta@test.com", "Student A", User.Role.STUDENT, true);
        studentA = new Student();
        studentA.setUser(studentUser);
        studentA.setBatch(batch);
        studentA.setSection(sectionB);
        studentA = studentRepository.save(studentA);

        language = new ProgrammingLanguage();
        language.setName("Java");
        language.setVersion("21");
        language.setExtension("java");
        language.setActive(true);
        language = languageRepository.save(language);

        assignmentB = new Assignment();
        assignmentB.setTitle("Teacher B Draft");
        assignmentB.setDescription("Secret problem");
        assignmentB.setTeacher(teacherB);
        assignmentB.setLanguage(language);
        assignmentB.setSections(List.of(sectionB));
        assignmentB.setDueDate(LocalDateTime.now().plusDays(5));
        assignmentB.setMaxScore(100);
        assignmentB.setStatus(Assignment.Status.DRAFT);
        assignmentB = assignmentRepository.save(assignmentB);

        submissionB = new Submission();
        submissionB.setAssignment(assignmentB);
        submissionB.setStudent(studentA);
        submissionB.setCode("public class SecretSolution {}");
        submissionB.setSubmitAt(LocalDateTime.now());
        submissionB.setStatus(Submission.Status.SUBMITTED);
        submissionB = submissionRepository.save(submissionB);

        adminToken = obtainToken("admin.rem@test.com", PASSWORD);
        teacherAToken = obtainToken("teachera@test.com", PASSWORD);
        teacherBToken = obtainToken("teacherb@test.com", PASSWORD);
        studentAToken = obtainToken("studenta@test.com", PASSWORD);
    }

    private User createUser(String email, String fullName, User.Role role, boolean active) {
        User u = new User();
        u.setEmail(email);
        u.setUsername(email);
        u.setFullName(fullName);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setActive(active);
        return userRepository.save(u);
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

    // ─── N2: Teacher ownership & scoping ────────────────────────────────────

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
                "dueDate", LocalDateTime.now().plusDays(2).toString(),
                "maxScore", 100
        ));
        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(teacherAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    // ─── N5: Exception handling ──────────────────────────────────────────────

    @Test
    void malformedJsonBody_returns400() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{bad-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").exists());
    }

    @Test
    void invalidPathParameterType_returns400() throws Exception {
        mockMvc.perform(get("/api/users/abc")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unsupportedHttpMethod_returns405() throws Exception {
        mockMvc.perform(delete("/api/auth/login")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isMethodNotAllowed());
    }

    @Test
    void unsupportedMediaType_returns415() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.TEXT_PLAIN)
                .content("hello"))
                .andExpect(status().isUnsupportedMediaType());
    }

    // ─── N9: Token invalidation on password change / reset ───────────────────

    @Test
    void changeMyPassword_invalidatesOldToken() throws Exception {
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
    }

    @Test
    void adminResetPassword_invalidatesTargetUsersOldToken() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("newPassword", "ResetPass1234"));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/password")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
                .andExpect(status().isUnauthorized());
    }

    // ─── N7: Last-admin & self-admin protection ──────────────────────────────

    @Test
    void admin_cannotDeleteSelf_returns409() throws Exception {
        mockMvc.perform(delete("/api/users/" + adminUser.getId())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());
    }

    @Test
    void admin_cannotDemoteSelf_returns409() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("role", "TEACHER"));
        mockMvc.perform(put("/api/users/" + adminUser.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void admin_cannotDeleteLastActiveAdmin_returns409() throws Exception {
        User secondAdmin = createUser("admin2@test.com", "Admin Two", User.Role.ADMIN, true);
        String secondAdminToken = obtainToken("admin2@test.com", PASSWORD);

        // Second admin deletes first admin (allowed because 2 active admins exist)
        mockMvc.perform(delete("/api/users/" + adminUser.getId())
                .header("Authorization", bearer(secondAdminToken)))
                .andExpect(status().isNoContent());

        // Second admin cannot delete themselves (both self-delete and last admin)
        mockMvc.perform(delete("/api/users/" + secondAdmin.getId())
                .header("Authorization", bearer(secondAdminToken)))
                .andExpect(status().isConflict());
    }

    @Test
    void admin_canDeactivateAndReactivateUser_andDeactivationBlocksTokenAndLogin() throws Exception {
        String deactivateBody = objectMapper.writeValueAsString(Map.of("active", false));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/status")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(deactivateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
                .andExpect(status().isUnauthorized());

        String loginBody = objectMapper.writeValueAsString(Map.of("email", "studenta@test.com", "password", PASSWORD));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody))
                .andExpect(status().isUnauthorized());

        String reactivateBody = objectMapper.writeValueAsString(Map.of("active", true));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/status")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(reactivateBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void nonAdmin_cannotChangeUserStatus_andAdminCannotDeactivateSelfOrLastAdmin() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("active", false));
        mockMvc.perform(put("/api/users/" + studentA.getId() + "/status")
                .header("Authorization", bearer(teacherAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/users/" + adminUser.getId() + "/status")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isConflict());

        User secondAdmin = createUser("admin3@test.com", "Admin Three", User.Role.ADMIN, true);
        String secondAdminToken = obtainToken("admin3@test.com", PASSWORD);
        mockMvc.perform(put("/api/users/" + adminUser.getId() + "/status")
                .header("Authorization", bearer(secondAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk());

        // Now secondAdmin is the last active admin
        mockMvc.perform(put("/api/users/" + secondAdmin.getId() + "/status")
                .header("Authorization", bearer(secondAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isConflict());
    }

    // ─── N1: Admin-only user creation ────────────────────────────────────────

    @Test
    void adminCreateUser_createsAdminAndTeacher_andBlocksNonAdmins() throws Exception {
        String teacherBody = objectMapper.writeValueAsString(Map.of(
                "name", "Created Teacher",
                "email", "created.teacher@test.com",
                "password", "Secure1234",
                "role", "TEACHER"
        ));
        mockMvc.perform(post("/api/users/admin")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(teacherBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("TEACHER"));

        String adminBody = objectMapper.writeValueAsString(Map.of(
                "name", "Created Admin",
                "email", "created.admin@test.com",
                "password", "Secure1234",
                "role", "ADMIN"
        ));
        mockMvc.perform(post("/api/users/admin")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(post("/api/users/admin")
                .header("Authorization", bearer(teacherAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/users/admin")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminBody))
                .andExpect(status().isForbidden());
    }

    // ─── N4: ADMIN removed from teacher-only endpoints ───────────────────────

    @Test
    void admin_cannotCreateAssignmentOrAccessTeacherAnalytics_returns403() throws Exception {
        String assignmentBody = objectMapper.writeValueAsString(Map.of(
                "title", "Admin Attempt",
                "description", "desc",
                "languageId", language.getId(),
                "sectionIds", List.of(sectionA.getId()),
                "dueDate", LocalDateTime.now().plusDays(3).toString(),
                "maxScore", 100
        ));
        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(assignmentBody))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(teacherAToken)))
                .andExpect(status().isOk());
    }

    // ─── N6: Dependent records protection on delete & role change ────────────

    @Test
    void deleteAndRoleChange_withDependentRecords_returns409() throws Exception {
        // studentA has submissionB
        mockMvc.perform(delete("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());

        String toTeacherBody = objectMapper.writeValueAsString(Map.of("role", "TEACHER"));
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toTeacherBody))
                .andExpect(status().isConflict());

        // teacherB has sectionB and assignmentB
        mockMvc.perform(delete("/api/users/" + teacherB.getId())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isConflict());

        String toStudentBody = objectMapper.writeValueAsString(Map.of("role", "STUDENT"));
        mockMvc.perform(put("/api/users/" + teacherB.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(toStudentBody))
                .andExpect(status().isConflict());

        // A user with no dependent records can still be deleted
        User cleanStudentUser = createUser("clean.student@test.com", "Clean Student", User.Role.STUDENT, true);
        Student cleanStudent = new Student();
        cleanStudent.setUser(cleanStudentUser);
        studentRepository.save(cleanStudent);

        mockMvc.perform(delete("/api/users/" + cleanStudentUser.getId())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isNoContent());
    }

    // ─── N8: Self-profile update ─────────────────────────────────────────────

    @Test
    void updateMyProfile_updatesNameAndEmail_invalidatesOldToken_andRejectsDuplicates() throws Exception {
        String dupBody = objectMapper.writeValueAsString(Map.of(
                "name", "Student A Updated",
                "email", "teachera@test.com"
        ));
        mockMvc.perform(put("/api/users/me")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(dupBody))
                .andExpect(status().isConflict());

        // Even if payload includes privileged fields, they are ignored (cannot escalate)
        String updateBody = objectMapper.writeValueAsString(Map.of(
                "name", "Student A New Name",
                "email", "studenta.new@test.com",
                "role", "ADMIN",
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

        // Old token must now be invalid
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(studentAToken)))
                .andExpect(status().isUnauthorized());

        // Login with new email works
        String newToken = obtainToken("studenta.new@test.com", PASSWORD);
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", bearer(newToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Student A New Name"));
    }

    // ─── N3: Submission due-date & graded-resubmission protection ────────────

    @Test
    void submitAfterDueDate_returns409() throws Exception {
        Assignment expired = new Assignment();
        expired.setTitle("Expired Assignment");
        expired.setDescription("Past due");
        expired.setTeacher(teacherB);
        expired.setLanguage(language);
        expired.setSections(List.of(sectionB));
        expired.setDueDate(LocalDateTime.now().minusMinutes(5));
        expired.setMaxScore(100);
        expired.setStatus(Assignment.Status.PUBLISHED);
        expired = assignmentRepository.save(expired);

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
    }

    @Test
    void resubmitUngradedWorks_resubmitAfterGradedReturns409AndPreservesGrade() throws Exception {
        Assignment published = new Assignment();
        published.setTitle("Active Assignment");
        published.setDescription("Open");
        published.setTeacher(teacherB);
        published.setLanguage(language);
        published.setSections(List.of(sectionB));
        published.setDueDate(LocalDateTime.now().plusDays(2));
        published.setMaxScore(50);
        published.setStatus(Assignment.Status.PUBLISHED);
        published = assignmentRepository.save(published);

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

        // Resubmit while SUBMITTED -> allowed
        String secondSubmit = objectMapper.writeValueAsString(Map.of(
                "assignmentId", published.getId(),
                "code", "class V2 {}",
                "languageId", language.getId()
        ));
        mockMvc.perform(post("/api/submissions")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(secondSubmit))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(submissionId))
                .andExpect(jsonPath("$.code").value("class V2 {}"));

        // Grade submission
        String gradeBody = objectMapper.writeValueAsString(Map.of("score", 45, "feedback", "Well done"));
        mockMvc.perform(put("/api/submissions/" + submissionId + "/grade")
                .header("Authorization", bearer(teacherBToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(gradeBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("GRADED"));

        // Resubmit after GRADED -> rejected with 409 and grade preserved
        mockMvc.perform(post("/api/submissions")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(firstSubmit))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/submissions/" + submissionId)
                .header("Authorization", bearer(studentAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.marks").value(45))
                .andExpect(jsonPath("$.feedback").value("Well done"))
                .andExpect(jsonPath("$.code").value("class V2 {}"));
    }

    // ─── N10: Analytics normalization, buckets, section filter, null metrics ─

    @Test
    void analytics_normalizesPercentagesAndRespectsFilters() throws Exception {
        Assignment a1 = new Assignment();
        a1.setTitle("Norm Test");
        a1.setDescription("desc");
        a1.setTeacher(teacherB);
        a1.setLanguage(language);
        a1.setSections(List.of(sectionB));
        a1.setDueDate(LocalDateTime.now().plusDays(2));
        a1.setMaxScore(50);
        a1.setStatus(Assignment.Status.PUBLISHED);
        a1 = assignmentRepository.save(a1);

        Submission graded = new Submission();
        graded.setAssignment(a1);
        graded.setStudent(studentA);
        graded.setCode("code");
        graded.setSubmitAt(LocalDateTime.now());
        graded.setMarks(45); // 45/50 = 90%
        graded.setStatus(Submission.Status.GRADED);
        submissionRepository.save(graded);

        // Teacher analytics filtered to sectionA (which has 0 of teacherB's assignments)
        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignmentCount").value(2))
                .andExpect(jsonPath("$.avgScore").value(90.0))
                .andExpect(jsonPath("$.scoreDistribution", hasSize(5)))
                .andExpect(jsonPath("$.scoreDistribution[4]").value(1));

        // Student analytics: normalized avgScore = 90.0, streak/rank = null
        mockMvc.perform(get("/api/analytics/student")
                .header("Authorization", bearer(studentAToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.avgScore").value(90.0))
                .andExpect(jsonPath("$.streak").value(nullValue()))
                .andExpect(jsonPath("$.rank").value(nullValue()));

        // Section analytics: percentage buckets
        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.scoreHistogram[4].bucket").value("81-100%"))
                .andExpect(jsonPath("$.scoreHistogram[4].count").value(1));
    }

    // ─── N11: Combined filters, sorting & list roster optimization ───────────

    @Test
    void paginationAndFilters_workTogetherAtDatabaseLevel() throws Exception {
        // Admin getUsers with both role=STUDENT and batchId
        mockMvc.perform(get("/api/users")
                .param("role", "STUDENT")
                .param("batchId", batch.getId().toString())
                .param("sort", "id,desc")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", hasItem(studentA.getId().intValue())));

        // Admin getUsers with role=TEACHER and batchId returns empty page
        mockMvc.perform(get("/api/users")
                .param("role", "TEACHER")
                .param("batchId", batch.getId().toString())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // Section list omits full student roster while keeping studentCount accurate
        mockMvc.perform(get("/api/sections")
                .param("batchId", batch.getId().toString())
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id==" + sectionB.getId() + ")].studentCount", hasItem(1)))
                .andExpect(jsonPath("$.content[?(@.id==" + sectionB.getId() + ")].students[0]").isEmpty());
    }

    // ─── N12: Assignment lifecycle & publish validation ──────────────────────

    @Test
    void assignmentUpdateAndPublishValidation() throws Exception {
        ProgrammingLanguage inactiveLang = new ProgrammingLanguage();
        inactiveLang.setName("Rust");
        inactiveLang.setVersion("1.75");
        inactiveLang.setExtension("rs");
        inactiveLang.setActive(false);
        inactiveLang = languageRepository.save(inactiveLang);

        // DRAFT update can change language to inactiveLang and sections to empty
        String draftUpdate = objectMapper.writeValueAsString(Map.of(
                "languageId", inactiveLang.getId(),
                "sectionIds", List.of()
        ));
        mockMvc.perform(put("/api/assignments/" + assignmentB.getId())
                .header("Authorization", bearer(teacherBToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(draftUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.languageId").value(inactiveLang.getId()))
                .andExpect(jsonPath("$.sectionIds", hasSize(0)));

        // Publish fails when sections empty / language inactive
        mockMvc.perform(put("/api/assignments/" + assignmentB.getId() + "/publish")
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isBadRequest());

        // Restore valid active language & section, then publish succeeds
        String fixDraft = objectMapper.writeValueAsString(Map.of(
                "languageId", language.getId(),
                "sectionIds", List.of(sectionB.getId()),
                "dueDate", LocalDateTime.now().plusDays(3).toString()
        ));
        mockMvc.perform(put("/api/assignments/" + assignmentB.getId())
                .header("Authorization", bearer(teacherBToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(fixDraft))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/assignments/" + assignmentB.getId() + "/publish")
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));

        // Changing language after publish returns 409
        String changeLangAfterPublish = objectMapper.writeValueAsString(Map.of(
                "languageId", inactiveLang.getId()
        ));
        mockMvc.perform(put("/api/assignments/" + assignmentB.getId())
                .header("Authorization", bearer(teacherBToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(changeLangAfterPublish))
                .andExpect(status().isConflict());
    }

    // ─── N13: Validation & DTOs ──────────────────────────────────────────────

    @Test
    void publicSignup_withoutRoleAndWithBatchId_createsStudentWithNullBatch() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name", "Signup Student",
                "email", "signup.norole@test.com",
                "password", "Secure1234",
                "batchId", batch.getId()
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"))
                .andExpect(jsonPath("$.batchId").value(nullValue()))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void submissionCodeExceedingMaxLength_returns400() throws Exception {
        String oversizedCode = "a".repeat(65537);
        String body = objectMapper.writeValueAsString(Map.of(
                "code", oversizedCode,
                "languageId", language.getId()
        ));
        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", bearer(studentAToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest());
    }

    // ─── N14: Legacy roles blocked from business operations ──────────────────

    @Test
    void legacyRoles_blockedFromBusinessOperations_returns403() throws Exception {
        createUser("deen@test.com", "Legacy Deen", User.Role.Deen, true);
        createUser("coord@test.com", "Legacy Coord", User.Role.Coordinator, true);
        String deenToken = obtainToken("deen@test.com", PASSWORD);
        String coordToken = obtainToken("coord@test.com", PASSWORD);

        for (String token : List.of(deenToken, coordToken)) {
            mockMvc.perform(get("/api/assignments/" + assignmentB.getId())
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/submissions/" + submissionB.getId())
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/batches")
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/languages")
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/sections")
                    .header("Authorization", bearer(token)))
                    .andExpect(status().isForbidden());
        }
    }

    // ─── N12: assignSection / unassignSection only allowed on DRAFT ──────────

    @Test
    void assignAndUnassignSection_allowedOnDraft_rejectedOnPublished() throws Exception {
        Section extraSection = new Section();
        extraSection.setName("SEC-B2");
        extraSection.setBatch(batch);
        extraSection.setTeacher(teacherB);
        extraSection = sectionRepository.save(extraSection);

        // Assign on DRAFT -> 204
        mockMvc.perform(post("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isNoContent());

        // Unassign on DRAFT -> 204
        mockMvc.perform(delete("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isNoContent());

        // Publish assignmentB
        mockMvc.perform(put("/api/assignments/" + assignmentB.getId() + "/publish")
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk());

        // Assign on PUBLISHED -> 409
        mockMvc.perform(post("/api/assignments/" + assignmentB.getId() + "/sections/" + extraSection.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isConflict());

        // Unassign on PUBLISHED -> 409
        mockMvc.perform(delete("/api/assignments/" + assignmentB.getId() + "/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isConflict());
    }

    // ─── N10: Section completion rate ignores duplicate submission rows ───────

    @Test
    void sectionCompletionRate_withDuplicateLegacySubmissions_usesUniquePairsAndCapsAt100() throws Exception {
        // Add a second student in sectionB (total 2 students in sectionB)
        User student2User = createUser("studentb2@test.com", "Student B2", User.Role.STUDENT, true);
        Student student2 = new Student();
        student2.setUser(student2User);
        student2.setBatch(batch);
        student2.setSection(sectionB);
        student2 = studentRepository.save(student2);

        Assignment published = new Assignment();
        published.setTitle("Completion Rate Test");
        published.setDescription("desc");
        published.setTeacher(teacherB);
        published.setLanguage(language);
        published.setSections(List.of(sectionB));
        published.setDueDate(LocalDateTime.now().plusDays(2));
        published.setMaxScore(100);
        published.setStatus(Assignment.Status.PUBLISHED);
        published = assignmentRepository.save(published);

        // Two duplicate legacy submission rows for studentA on the same assignment (student2 has 0)
        Submission dup1 = new Submission();
        dup1.setAssignment(published);
        dup1.setStudent(studentA);
        dup1.setCode("v1");
        dup1.setSubmitAt(LocalDateTime.now());
        dup1.setStatus(Submission.Status.SUBMITTED);
        submissionRepository.save(dup1);

        Submission dup2 = new Submission();
        dup2.setAssignment(published);
        dup2.setStudent(studentA);
        dup2.setCode("v2");
        dup2.setSubmitAt(LocalDateTime.now());
        dup2.setStatus(Submission.Status.SUBMITTED);
        submissionRepository.save(dup2);

        // 1 unique (assignment, student) pair out of 2*1 = 50.0% (not 100.0%)
        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completionRate").value(50.0));

        // Now student2 also submits -> 2 unique pairs out of 2*1 = 100.0% (not 150.0%)
        Submission s2Sub = new Submission();
        s2Sub.setAssignment(published);
        s2Sub.setStudent(student2);
        s2Sub.setCode("s2");
        s2Sub.setSubmitAt(LocalDateTime.now());
        s2Sub.setStatus(Submission.Status.SUBMITTED);
        submissionRepository.save(s2Sub);

        mockMvc.perform(get("/api/analytics/sections/" + sectionB.getId())
                .header("Authorization", bearer(teacherBToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.completionRate").value(100.0));
    }

    // ─── N13: User update email validation ───────────────────────────────────

    @Test
    void updateUserEmail_nullEmptyWhitespaceInvalidDuplicateAndValid() throws Exception {
        // 1. Null email -> no email change (200)
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Renamed Student\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Renamed Student"))
                .andExpect(jsonPath("$.email").value("studenta@test.com"));

        // 2. Empty email -> 400
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"\"}"))
                .andExpect(status().isBadRequest());

        // 3. Whitespace-only email -> 400
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"   \"}"))
                .andExpect(status().isBadRequest());

        // 4. Invalid format -> 400
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest());

        // 5. Duplicate email -> 409
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"teachera@test.com\"}"))
                .andExpect(status().isConflict());

        // 6. Valid email -> 200
        mockMvc.perform(put("/api/users/" + studentA.getId())
                .header("Authorization", bearer(adminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"studenta.updated@test.com\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("studenta.updated@test.com"));
    }

    // ─── N11: Batch list bulk query integration check ────────────────────────

    @Test
    void getAllBatches_returnsAccurateCountsAndSectionIds() throws Exception {
        mockMvc.perform(get("/api/batches")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id==" + batch.getId() + ")].studentCount", hasItem(1)))
                .andExpect(jsonPath("$[?(@.id==" + batch.getId() + ")].sectionCount", hasItem(3)));
    }
}
