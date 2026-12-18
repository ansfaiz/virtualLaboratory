package com.virtualLaboratory.execution;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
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

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RunCodeEndpointIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired CollegeRepository collegeRepository;
    @Autowired DepartmentRepository departmentRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired TeacherRepository teacherRepository;
    @Autowired ProgrammingLanguageRepository languageRepository;
    @Autowired SubmissionRepository submissionRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    private String studentToken;
    private String teacherToken;
    private ProgrammingLanguage activeLanguage;
    private ProgrammingLanguage inactiveLanguage;

    @BeforeEach
    void setUp() throws Exception {
        User ga = new User();
        ga.setEmail("exec.ga@test.com");
        ga.setFullName("Exec GA");
        ga.setPassword(passwordEncoder.encode(PASSWORD));
        ga.setRole(User.Role.GLOBAL_ADMIN);
        ga.setAccountStatus(User.AccountStatus.ACTIVE);
        ga = userRepository.save(ga);

        College college = new College();
        college.setName("Exec College");
        college.setCode("EXEC-1");
        college.setOfficialEmail("exec@college.edu");
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(ga);
        college.setApprovedAt(Instant.now());
        college = collegeRepository.save(college);

        Department department = new Department();
        department.setCollege(college);
        department.setName("Exec CS");
        department.setCode("EXEC-CS");
        department.setActive(true);
        department = departmentRepository.save(department);

        User studentUser = new User();
        studentUser.setCollege(college);
        studentUser.setEmail("exec.student@test.com");
        studentUser.setFullName("Exec Student");
        studentUser.setPassword(passwordEncoder.encode(PASSWORD));
        studentUser.setRole(User.Role.STUDENT);
        studentUser.setAccountStatus(User.AccountStatus.ACTIVE);
        userRepository.save(studentUser);

        Student student = new Student();
        student.setUser(studentUser);
        student.setCollege(college);
        student.setDepartment(department);
        student.setRollNumber("ROLL-EXEC-1");
        studentRepository.save(student);

        User teacherUser = new User();
        teacherUser.setCollege(college);
        teacherUser.setEmail("exec.teacher@test.com");
        teacherUser.setFullName("Exec Teacher");
        teacherUser.setPassword(passwordEncoder.encode(PASSWORD));
        teacherUser.setRole(User.Role.TEACHER);
        teacherUser.setAccountStatus(User.AccountStatus.ACTIVE);
        userRepository.save(teacherUser);

        Teacher teacher = new Teacher();
        teacher.setUser(teacherUser);
        teacher.setCollege(college);
        teacher.setDepartment(department);
        teacher.setEmployeeId("EMP-EXEC-1");
        teacherRepository.save(teacher);

        activeLanguage = new ProgrammingLanguage();
        activeLanguage.setName("Python");
        activeLanguage.setVersion("3.11");
        activeLanguage.setExtension(".py");
        activeLanguage.setActive(true);
        activeLanguage = languageRepository.save(activeLanguage);

        inactiveLanguage = new ProgrammingLanguage();
        inactiveLanguage.setName("Rust");
        inactiveLanguage.setVersion("1.75");
        inactiveLanguage.setExtension(".rs");
        inactiveLanguage.setActive(false);
        inactiveLanguage = languageRepository.save(inactiveLanguage);

        studentToken = obtainToken("exec.student@test.com");
        teacherToken = obtainToken("exec.teacher@test.com");
    }

    @Test
    void runCode_unauthenticated_returns401() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "print(1)",
            "languageId", activeLanguage.getId()
        ));
        mockMvc.perform(post("/api/submissions/run")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void runCode_asTeacher_returns403() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "print(1)",
            "languageId", activeLanguage.getId()
        ));
        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + teacherToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isForbidden());
    }

    @Test
    void runCode_unknownLanguage_returns404() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "print(1)",
            "languageId", 999999L
        ));
        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Language not found"));
    }

    @Test
    void runCode_inactiveLanguage_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "fn main() {}",
            "languageId", inactiveLanguage.getId()
        ));
        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Language is not active"));
    }

    @Test
    void runCode_oversizedStdin_returns400() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "print(input())",
            "languageId", activeLanguage.getId(),
            "stdin", "a".repeat(16385)
        ));
        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isBadRequest());
    }

    @Test
    void runCode_validRequestWithNoProviderConfigured_returns503WithoutSavingSubmission() throws Exception {
        long beforeCount = submissionRepository.count();
        String body = objectMapper.writeValueAsString(Map.of(
            "code", "print('hello')",
            "languageId", activeLanguage.getId(),
            "stdin", ""
        ));

        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.error").exists())
            .andExpect(jsonPath("$.message").value("Code execution is unavailable: no execution provider is configured"));

        assertEquals(beforeCount, submissionRepository.count());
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
