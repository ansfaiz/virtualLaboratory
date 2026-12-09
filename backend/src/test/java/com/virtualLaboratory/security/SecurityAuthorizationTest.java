package com.virtualLaboratory.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for security authorization rules.
 * Uses H2 in-memory database (test profile).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class SecurityAuthorizationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    private String adminToken;
    private String teacherToken;
    private String studentToken;
    private Long studentUserId;
    private Long teacherUserId;

    @BeforeEach
    void setUp() throws Exception {
        // Create ADMIN
        User admin = new User();
        admin.setEmail("admin@test.com");
        admin.setUsername("admin_test");
        admin.setFullName("Admin User");
        admin.setPassword(passwordEncoder.encode(PASSWORD));
        admin.setRole(User.Role.ADMIN);
        admin.setActive(true);
        userRepository.save(admin);

        // Create TEACHER
        User teacherUser = new User();
        teacherUser.setEmail("teacher@test.com");
        teacherUser.setUsername("teacher_test");
        teacherUser.setFullName("Teacher User");
        teacherUser.setPassword(passwordEncoder.encode(PASSWORD));
        teacherUser.setRole(User.Role.TEACHER);
        teacherUser.setActive(true);
        userRepository.save(teacherUser);
        teacherUserId = teacherUser.getId();

        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        teacherRepository.save(teacher);

        // Create STUDENT
        User studentUser = new User();
        studentUser.setEmail("student@test.com");
        studentUser.setUsername("student_test");
        studentUser.setFullName("Student User");
        studentUser.setPassword(passwordEncoder.encode(PASSWORD));
        studentUser.setRole(User.Role.STUDENT);
        studentUser.setActive(true);
        userRepository.save(studentUser);
        studentUserId = studentUser.getId();

        Student student = new Student();
        student.setUser(studentUser);
        studentRepository.save(student);

        adminToken   = obtainToken("admin@test.com",   PASSWORD);
        teacherToken = obtainToken("teacher@test.com", PASSWORD);
        studentToken = obtainToken("student@test.com", PASSWORD);
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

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

    // ─── Authentication Tests ────────────────────────────────────────────────

    @Test
    void login_validCredentials_returns200() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", "admin@test.com", "password", PASSWORD));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty());
    }

    @Test
    void login_wrongPassword_returns401() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", "admin@test.com", "password", "WrongPassword1"));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_inactiveUser_returns401() throws Exception {
        User inactive = new User();
        inactive.setEmail("inactive@test.com");
        inactive.setUsername("inactive_test");
        inactive.setFullName("Inactive");
        inactive.setPassword(passwordEncoder.encode(PASSWORD));
        inactive.setRole(User.Role.STUDENT);
        inactive.setActive(false);
        userRepository.save(inactive);

        String body = objectMapper.writeValueAsString(Map.of("email", "inactive@test.com", "password", PASSWORD));
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_missingToken_returns401() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    // ─── Public Registration ─────────────────────────────────────────────────

    @Test
    void publicSignup_withAdminRoleInBody_createsStudentNotAdmin() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name",     "New User",
                "email",    "newuser@test.com",
                "password", "Secure1234",
                "role",     "ADMIN"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    @Test
    void publicSignup_withTeacherRoleInBody_createsStudentNotTeacher() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "name",     "Fake Teacher",
                "email",    "newteachertry@test.com",
                "password", "Secure1234",
                "role",     "TEACHER"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("STUDENT"));
    }

    // ─── User Authorization Tests ────────────────────────────────────────────

    @Test
    void getUsers_asAdmin_returns200() throws Exception {
        mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void getUsers_asTeacher_returns403() throws Exception {
        mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUsers_asStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/users")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUserById_asStudent_ownProfile_returns200() throws Exception {
        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isOk());
    }

    @Test
    void getUserById_asStudent_otherProfile_returns403() throws Exception {
        mockMvc.perform(get("/api/users/" + teacherUserId)
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUserById_asTeacher_anyProfile_returns403() throws Exception {
        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getUserById_asAdmin_anyProfile_returns200() throws Exception {
        mockMvc.perform(get("/api/users/" + studentUserId)
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void updateUser_asTeacher_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("fullName", "Hacker"));
        mockMvc.perform(put("/api/users/" + studentUserId)
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void updateUser_asStudent_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("fullName", "Hacker"));
        mockMvc.perform(put("/api/users/" + studentUserId)
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteUser_asTeacher_returns403() throws Exception {
        mockMvc.perform(delete("/api/users/" + studentUserId)
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteUser_asStudent_returns403() throws Exception {
        mockMvc.perform(delete("/api/users/" + studentUserId)
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    // ─── Password Endpoints ──────────────────────────────────────────────────

    @Test
    void resetPassword_asStudent_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("newPassword", "NewPass123"));
        mockMvc.perform(put("/api/users/" + studentUserId + "/password")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void resetPassword_asTeacher_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("newPassword", "NewPass123"));
        mockMvc.perform(put("/api/users/" + studentUserId + "/password")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void changeMyPassword_wrongCurrentPassword_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "currentPassword", "WrongCurrentPwd1",
                "newPassword",     "NewSecure1234"
        ));
        mockMvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void changeMyPassword_correctCurrentPassword_returns200() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "currentPassword", PASSWORD,
                "newPassword",     "NewSecure1234"
        ));
        mockMvc.perform(put("/api/users/me/password")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isNoContent());
    }

    // ─── Assignment Authorization ────────────────────────────────────────────

    @Test
    void createAssignment_asStudent_returns403() throws Exception {
        // Send a structurally valid body; security should reject before service layer
        String body = objectMapper.writeValueAsString(Map.of(
                "title", "Test Assignment", "description", "desc",
                "maxScore", 100, "dueDate", "2025-12-01T00:00:00Z",
                "languageId", 1, "sectionIds", new long[]{1L}
        ));
        mockMvc.perform(post("/api/assignments")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void publishAssignment_asStudent_returns403() throws Exception {
        mockMvc.perform(put("/api/assignments/1/publish")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    // ─── Submission Authorization ────────────────────────────────────────────

    @Test
    void gradeSubmission_asStudent_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("score", 90, "feedback", "Good"));
        mockMvc.perform(put("/api/submissions/1/grade")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void getAllSubmissions_asAdmin_returns200() throws Exception {
        mockMvc.perform(get("/api/submissions")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void getAllSubmissions_asStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/submissions")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void getMySubmissions_asStudent_returns200() throws Exception {
        mockMvc.perform(get("/api/submissions/my")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isOk());
    }

    @Test
    void getMySubmissions_asTeacher_returns403() throws Exception {
        mockMvc.perform(get("/api/submissions/my")
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    // ─── Batch / Section / Language Authorization ────────────────────────────

    @Test
    void createBatch_asStudent_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("name", "Batch X", "year", 2024, "startDate", "2024-01-01"));
        mockMvc.perform(post("/api/batches")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void createBatch_asTeacher_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("name", "Batch X", "year", 2024, "startDate", "2024-01-01"));
        mockMvc.perform(post("/api/batches")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteSection_asTeacher_returns403() throws Exception {
        mockMvc.perform(delete("/api/sections/1")
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteSection_asStudent_returns403() throws Exception {
        mockMvc.perform(delete("/api/sections/1")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void createLanguage_asStudent_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("name", "Python", "version", "3.11", "extension", "py"));
        mockMvc.perform(post("/api/languages")
                .header("Authorization", bearer(studentToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void createLanguage_asTeacher_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("name", "Python", "version", "3.11", "extension", "py"));
        mockMvc.perform(post("/api/languages")
                .header("Authorization", bearer(teacherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isForbidden());
    }

    // ─── Analytics Authorization ─────────────────────────────────────────────

    @Test
    void adminAnalytics_asStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/analytics/admin")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAnalytics_asTeacher_returns403() throws Exception {
        mockMvc.perform(get("/api/analytics/admin")
                .header("Authorization", bearer(teacherToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminAnalytics_asAdmin_returns200() throws Exception {
        mockMvc.perform(get("/api/analytics/admin")
                .header("Authorization", bearer(adminToken)))
                .andExpect(status().isOk());
    }

    @Test
    void teacherAnalytics_asStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }

    @Test
    void sectionAnalytics_asStudent_returns403() throws Exception {
        mockMvc.perform(get("/api/analytics/sections/1")
                .header("Authorization", bearer(studentToken)))
                .andExpect(status().isForbidden());
    }
}
