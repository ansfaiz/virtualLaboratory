package com.virtualLaboratory.execution.adapter.jdoodle;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.execution.CodeExecutionProvider;
import com.virtualLaboratory.execution.ExecutionConfig;
import com.virtualLaboratory.execution.ExecutionProperties;
import com.virtualLaboratory.execution.adapter.UnavailableExecutionProvider;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.SubmissionRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.web.client.RestClientAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.util.Map;

import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
    "app.execution.provider=jdoodle",
    "app.jdoodle.base-url=https://mock.jdoodle.local/v1",
    "app.jdoodle.client-id=spring-test-id",
    "app.jdoodle.client-secret=spring-test-secret",
    "spring.main.allow-bean-definition-overriding=true"
})
@AutoConfigureMockMvc
@Transactional
class JdoodleProviderSelectionIntegrationTest {

    @TestConfiguration
    static class MockJdoodleHttpConfig {
        @Bean
        RestClient.Builder jdoodleTestRestClientBuilder() {
            return RestClient.builder().baseUrl("https://mock.jdoodle.local/v1");
        }

        @Bean
        MockRestServiceServer mockJdoodleServer(RestClient.Builder jdoodleTestRestClientBuilder) {
            return MockRestServiceServer.bindTo(jdoodleTestRestClientBuilder).build();
        }

        @Bean(name = "jdoodleRestClient")
        RestClient jdoodleRestClient(RestClient.Builder jdoodleTestRestClientBuilder,
                                     MockRestServiceServer mockJdoodleServer) {
            return jdoodleTestRestClientBuilder.build();
        }
    }

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired CodeExecutionProvider activeProvider;
    @Autowired MockRestServiceServer mockJdoodleServer;
    @Autowired CollegeRepository collegeRepository;
    @Autowired DepartmentRepository departmentRepository;
    @Autowired UserRepository userRepository;
    @Autowired StudentRepository studentRepository;
    @Autowired ProgrammingLanguageRepository languageRepository;
    @Autowired SubmissionRepository submissionRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private String studentToken;
    private ProgrammingLanguage pythonLanguage;

    @BeforeEach
    void setUp() throws Exception {
        mockJdoodleServer.reset();

        User ga = new User();
        ga.setEmail("jdoodle.ga@test.com");
        ga.setFullName("JDoodle GA");
        ga.setPassword(passwordEncoder.encode("Password123"));
        ga.setRole(User.Role.GLOBAL_ADMIN);
        ga.setAccountStatus(User.AccountStatus.ACTIVE);
        ga = userRepository.save(ga);

        College college = new College();
        college.setName("JDoodle College");
        college.setCode("JD-1");
        college.setOfficialEmail("jdoodle@college.edu");
        college.setStatus(College.Status.ACTIVE);
        college.setApprovedBy(ga);
        college.setApprovedAt(Instant.now());
        college = collegeRepository.save(college);

        Department department = new Department();
        department.setCollege(college);
        department.setName("JD CS");
        department.setCode("JD-CS");
        department.setActive(true);
        department = departmentRepository.save(department);

        User studentUser = new User();
        studentUser.setCollege(college);
        studentUser.setEmail("jdoodle.student@test.com");
        studentUser.setFullName("JDoodle Student");
        studentUser.setPassword(passwordEncoder.encode("Password123"));
        studentUser.setRole(User.Role.STUDENT);
        studentUser.setAccountStatus(User.AccountStatus.ACTIVE);
        userRepository.save(studentUser);

        Student student = new Student();
        student.setUser(studentUser);
        student.setCollege(college);
        student.setDepartment(department);
        student.setRollNumber("ROLL-JD-1");
        studentRepository.save(student);

        pythonLanguage = new ProgrammingLanguage();
        pythonLanguage.setName("Python");
        pythonLanguage.setVersion("3.12");
        pythonLanguage.setExtension(".py");
        pythonLanguage.setActive(true);
        pythonLanguage = languageRepository.save(pythonLanguage);

        String loginBody = objectMapper.writeValueAsString(
            Map.of("email", "jdoodle.student@test.com", "password", "Password123")
        );
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody))
            .andExpect(status().isOk())
            .andReturn();
        studentToken = (String) objectMapper.readValue(
            loginResult.getResponse().getContentAsString(), Map.class
        ).get("token");
    }

    @Test
    void whenProviderIsJdoodle_jdoodleExecutionProviderIsSelectedAndExecutesRunCode() throws Exception {
        assertInstanceOf(JdoodleExecutionProvider.class, activeProvider);
        long beforeSubmissions = submissionRepository.count();

        mockJdoodleServer.expect(requestTo("https://mock.jdoodle.local/v1/execute"))
            .andRespond(withSuccess(
                """
                {"output":"Hello JDoodle\\n","statusCode":200,"memory":"8192","cpuTime":"0.03"}
                """,
                MediaType.APPLICATION_JSON
            ));

        String runBody = objectMapper.writeValueAsString(Map.of(
            "code", "print('Hello JDoodle')",
            "languageId", pythonLanguage.getId(),
            "stdin", ""
        ));

        mockMvc.perform(post("/api/submissions/run")
                .header("Authorization", "Bearer " + studentToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(runBody))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.stdout").value("Hello JDoodle\n"))
            .andExpect(jsonPath("$.stderr").value(""))
            .andExpect(jsonPath("$.exitCode").value(nullValue()))
            .andExpect(jsonPath("$.executionMs").value(30));

        mockJdoodleServer.verify();
        assertEquals(beforeSubmissions, submissionRepository.count());
    }

    @Test
    void whenProviderIsNotJdoodle_unavailableFallbackIsSelected() {
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RestClientAutoConfiguration.class))
            .withUserConfiguration(ExecutionConfig.class, JdoodleConfig.class, JdoodleExecutionProvider.class)
            .withPropertyValues("app.execution.provider=none")
            .run(context -> {
                CodeExecutionProvider provider = context.getBean(CodeExecutionProvider.class);
                assertInstanceOf(UnavailableExecutionProvider.class, provider);
                assertEquals(0, context.getBeansOfType(JdoodleExecutionProvider.class).size());
                assertEquals("none", context.getBean(ExecutionProperties.class).getProvider());
            });
    }
}
