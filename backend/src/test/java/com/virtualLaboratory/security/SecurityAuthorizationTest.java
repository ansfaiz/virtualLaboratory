package com.virtualLaboratory.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.StudentRepository;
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
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for Stage 2 role standardization and security authorization rules.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityAuthorizationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CollegeRepository collegeRepository;
    @Autowired DeanAppointmentRepository deanAppointmentRepository;
    @Autowired DepartmentRepository departmentRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired EmailReservationService emailReservationService;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    private String globalAdminToken;
    private String deanToken;
    private String teacherToken;
    private String studentToken;
    private Long studentUserId;
    private Long teacherUserId;
    private College college;
    private Department department;

    @BeforeEach
    void setUp() throws Exception {
        User globalAdmin = createUser("ga@test.com", "Global Admin", User.Role.GLOBAL_ADMIN, null, User.AccountStatus.ACTIVE);

        college = new College();
        college.setName("Auth Test College");
        college.setCode("AUTH-1");
        college.setOfficialEmail("office@auth.edu");
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(globalAdmin);
        college.setApprovedAt(Instant.now());
        college = collegeRepository.save(college);

        department = new Department();
        department.setCollege(college);
        department.setName("Computer Science");
        department.setCode("CSE");
        department.setActive(true);
        department = departmentRepository.save(department);

        User deanUser = createUser("dean@test.com", "Dean User", User.Role.DEAN, college, User.AccountStatus.ACTIVE);
        DeanAppointment da = new DeanAppointment();
        da.setCollege(college);
        da.setUser(deanUser);
        da.setDesignation("Dean");
        da.setActive(true);
        da.setAppointedBy(globalAdmin);
        da.setAppointedAt(Instant.now());
        deanAppointmentRepository.save(da);

        User teacherUser = createUser("teacher@test.com", "Teacher User", User.Role.TEACHER, college, User.AccountStatus.ACTIVE);
        teacherUserId = teacherUser.getId();
        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        teacher.setCollege(college);
        teacher.setDepartment(department);
        teacher.setEmployeeId("EMP-AUTH-1");
        teacherRepository.save(teacher);

        User studentUser = createUser("student@test.com", "Student User", User.Role.STUDENT, college, User.AccountStatus.ACTIVE);
        studentUserId = studentUser.getId();
        Student student = new Student();
        student.setUser(studentUser);
        student.setCollege(college);
        student.setDepartment(department);
        student.setRollNumber("ROLL-AUTH-1");
        studentRepository.save(student);

        globalAdminToken = obtainToken("ga@test.com", PASSWORD);
        deanToken        = obtainToken("dean@test.com", PASSWORD);
        teacherToken     = obtainToken("teacher@test.com", PASSWORD);
        studentToken     = obtainToken("student@test.com", PASSWORD);
    }

    private User createUser(String email, String name, User.Role role, College col, User.AccountStatus status) {
        User u = new User();
        u.setCollege(col);
        u.setEmail(email);
        u.setFullName(name);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setAccountStatus(status);
        u.setTokenVersion(0);
        User saved = userRepository.save(u);
        emailReservationService.claimForUser(email, saved.getId(), EmailReservationService.mapUserStatus(status));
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
    void login_validCredentials_returns200AndCollegeClaims() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", "dean@test.com", "password", PASSWORD));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.role").value("DEAN"))
            .andExpect(jsonPath("$.user.collegeId").value(college.getId()))
            .andExpect(jsonPath("$.user.collegeName").value("Auth Test College"));
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", "ga@test.com", "password", "WrongPassword1"));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void login_inactiveOrPendingOrRejectedUser_returns401() throws Exception {
        createUser("inactive@test.com", "Inactive", User.Role.STUDENT, college, User.AccountStatus.INACTIVE);
        createUser("pending@test.com", "Pending", User.Role.STUDENT, college, User.AccountStatus.PENDING_APPROVAL);
        createUser("rejected@test.com", "Rejected", User.Role.STUDENT, college, User.AccountStatus.REJECTED);

        for (String email : new String[]{"inactive@test.com", "pending@test.com", "rejected@test.com"}) {
            String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
            mockMvc.perform(post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void protectedEndpoint_missingToken_returns401() throws Exception {
        mockMvc.perform(get("/api/users"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void publicPostUsers_registersPendingStudentWithoutJwt_andRejectsPrivilegedRole() throws Exception {
        String validBody = objectMapper.writeValueAsString(Map.of(
            "name", "New Student",
            "email", "newuser@test.com",
            "password", "Secure1234",
            "collegeId", college.getId(),
            "departmentId", department.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026AUTH099"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(validBody))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountStatus").value("PENDING_APPROVAL"))
            .andExpect(jsonPath("$.token").doesNotExist());

        String deanAttempt = objectMapper.writeValueAsString(Map.of(
            "name", "Escalated Dean",
            "email", "evil@test.com",
            "password", "Secure1234",
            "collegeId", college.getId(),
            "departmentId", department.getId(),
            "accountType", "DEAN",
            "employeeId", "EMP-EVIL"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(deanAttempt))
            .andExpect(status().isBadRequest());
    }

    @Test
    void getUsers_asDean_returns200_andAsGlobalAdminTeacherStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk());

        for (String token : new String[]{globalAdminToken, teacherToken, studentToken}) {
            mockMvc.perform(get("/api/users")
                    .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void getUserById_respectsDeanAndSelfOnlyRules() throws Exception {
        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/" + teacherUserId)
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(globalAdminToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk());
    }

    @Test
    void userWriteEndpoints_asTeacherOrStudentOrGlobalAdmin_return403() throws Exception {
        String updateBody = objectMapper.writeValueAsString(Map.of("name", "Hacker"));
        String pwBody = objectMapper.writeValueAsString(Map.of("newPassword", "NewPass123"));

        for (String token : new String[]{teacherToken, studentToken, globalAdminToken}) {
            mockMvc.perform(put("/api/users/" + studentUserId)
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(updateBody))
                .andExpect(status().isForbidden());

            mockMvc.perform(delete("/api/users/" + studentUserId)
                    .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());

            mockMvc.perform(put("/api/users/" + studentUserId + "/password")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(pwBody))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void changeMyPassword_validAndInvalidCurrentPassword() throws Exception {
        String wrongBody = objectMapper.writeValueAsString(Map.of(
            "currentPassword", "WrongCurrentPwd1",
            "newPassword", "NewSecure1234"
        ));
        mockMvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(wrongBody))
            .andExpect(status().isBadRequest());

        String validBody = objectMapper.writeValueAsString(Map.of(
            "currentPassword", PASSWORD,
            "newPassword", "NewSecure1234"
        ));
        mockMvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(validBody))
            .andExpect(status().isNoContent());
    }

    @Test
    void academicEndpoints_rejectGlobalAdminAndRespectRoleBoundaries() throws Exception {
        String assignmentBody = objectMapper.writeValueAsString(Map.of(
            "title", "Test Assignment", "description", "desc",
            "maxScore", 100, "dueDate", "2027-12-01T00:00:00Z",
            "languageId", 1, "sectionIds", new long[]{1L}
        ));
        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(assignmentBody))
            .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(globalAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(assignmentBody))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/assignments/1/publish")
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/submissions/1/grade")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("score", 90, "feedback", "Good"))))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/submissions")
                .header("Authorization", bearer(globalAdminToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/submissions/my")
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/submissions/my")
                .header("Authorization", bearer(teacherToken)))
            .andExpect(status().isForbidden());
    }

    @Test
    void batchSectionLanguageAndAnalyticsAuthorization() throws Exception {
        String batchBody = objectMapper.writeValueAsString(Map.of("name", "Batch X", "year", 2026, "startDate", "2026-01-01"));
        for (String token : new String[]{globalAdminToken, teacherToken, studentToken}) {
            mockMvc.perform(post("/api/batches")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(batchBody))
                .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/batches")
                .header("Authorization", bearer(deanToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(batchBody))
            .andExpect(status().isCreated());

        // Coordinator-only section writes return 403 for all Stage 2 roles
        for (String token : new String[]{globalAdminToken, deanToken, teacherToken, studentToken}) {
            mockMvc.perform(delete("/api/sections/1")
                    .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
        }

        // Languages: GLOBAL_ADMIN writes; others receive 403
        String langBody = objectMapper.writeValueAsString(Map.of("name", "Python", "version", "3.11", "extension", ".py"));
        for (String token : new String[]{deanToken, teacherToken, studentToken}) {
            mockMvc.perform(post("/api/languages")
                    .header("Authorization", bearer(token))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(langBody))
                .andExpect(status().isForbidden());
        }
        mockMvc.perform(post("/api/languages")
                .header("Authorization", bearer(globalAdminToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(langBody))
            .andExpect(status().isCreated());

        // Analytics endpoints
        mockMvc.perform(get("/api/analytics/global-admin")
                .header("Authorization", bearer(globalAdminToken)))
            .andExpect(status().isOk());
        mockMvc.perform(get("/api/analytics/global-admin")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/dean")
                .header("Authorization", bearer(deanToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.collegeName").value("Auth Test College"));
        mockMvc.perform(get("/api/analytics/dean")
                .header("Authorization", bearer(globalAdminToken)))
            .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/analytics/sections/1")
                .header("Authorization", bearer(studentToken)))
            .andExpect(status().isForbidden());
    }
}
