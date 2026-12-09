package com.virtualLaboratory.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.dto.assignment.AssignmentDTO;
import com.virtualLaboratory.dto.assignment.AssignmentWithStatusDTO;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.ProgrammingLanguageRepository;
import com.virtualLaboratory.repository.SectionRepository;
import com.virtualLaboratory.repository.StudentRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.AssignmentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deliberately does NOT use @Transactional at class/test level so that
 * spring.jpa.open-in-view=false is exercised faithfully across HTTP and service calls.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AssignmentReadLazyLoadingIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AssignmentService assignmentService;
    @Autowired private UserRepository userRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private ProgrammingLanguageRepository languageRepository;
    @Autowired private AssignmentRepository assignmentRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TransactionTemplate transactionTemplate;

    private User teacherUser;
    private User studentUser;
    private Teacher teacher;
    private Student student;
    private Batch batch;
    private Section section1;
    private Section section2;
    private ProgrammingLanguage language;
    private Assignment draftAssignment;
    private Assignment publishedAssignment;
    private String teacherToken;
    private String studentToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            teacherUser = new User();
            teacherUser.setEmail("lazy.teacher@test.com");
            teacherUser.setUsername("lazy_teacher");
            teacherUser.setFullName("Lazy Teacher");
            teacherUser.setPassword(passwordEncoder.encode(PASSWORD));
            teacherUser.setRole(User.Role.TEACHER);
            teacherUser.setActive(true);
            teacherUser = userRepository.save(teacherUser);

            teacher = new Teacher();
            teacher.setUser(teacherUser);
            teacher = teacherRepository.save(teacher);

            batch = new Batch();
            batch.setName("Lazy-Batch-2026");
            batch.setYear(2026);
            batch = batchRepository.save(batch);

            section1 = new Section();
            section1.setName("Sec-1");
            section1.setBatch(batch);
            section1.setTeacher(teacher);
            section1 = sectionRepository.save(section1);

            section2 = new Section();
            section2.setName("Sec-2");
            section2.setBatch(batch);
            section2.setTeacher(teacher);
            section2 = sectionRepository.save(section2);

            studentUser = new User();
            studentUser.setEmail("lazy.student@test.com");
            studentUser.setUsername("lazy_student");
            studentUser.setFullName("Lazy Student");
            studentUser.setPassword(passwordEncoder.encode(PASSWORD));
            studentUser.setRole(User.Role.STUDENT);
            studentUser.setActive(true);
            studentUser = userRepository.save(studentUser);

            student = new Student();
            student.setUser(studentUser);
            student.setBatch(batch);
            student.setSection(section1);
            student = studentRepository.save(student);

            language = new ProgrammingLanguage();
            language.setName("Java-LazyTest");
            language.setVersion("21");
            language.setExtension(".java");
            language.setActive(true);
            language = languageRepository.save(language);

            draftAssignment = new Assignment();
            draftAssignment.setTitle("Draft Linked List");
            draftAssignment.setDescription("Draft problem description");
            draftAssignment.setStarterCode("class Main {}");
            draftAssignment.setLanguage(language);
            draftAssignment.setTeacher(teacher);
            draftAssignment.setDueDate(Instant.now().plus(7, ChronoUnit.DAYS));
            draftAssignment.setMaxScore(100);
            draftAssignment.setStatus(Assignment.Status.DRAFT);
            draftAssignment.setSections(List.of(section1));
            draftAssignment = assignmentRepository.save(draftAssignment);

            publishedAssignment = new Assignment();
            publishedAssignment.setTitle("Published Binary Tree");
            publishedAssignment.setDescription("Published problem description");
            publishedAssignment.setStarterCode("class Tree {}");
            publishedAssignment.setLanguage(language);
            publishedAssignment.setTeacher(teacher);
            publishedAssignment.setDueDate(Instant.now().plus(14, ChronoUnit.DAYS));
            publishedAssignment.setMaxScore(150);
            publishedAssignment.setStatus(Assignment.Status.PUBLISHED);
            publishedAssignment.setSections(List.of(section1, section2));
            publishedAssignment = assignmentRepository.save(publishedAssignment);
        });

        teacherToken = obtainToken("lazy.teacher@test.com");
        studentToken = obtainToken("lazy.student@test.com");
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        transactionTemplate.executeWithoutResult(status -> {
            if (draftAssignment != null) {
                assignmentRepository.deleteById(draftAssignment.getId());
            }
            if (publishedAssignment != null) {
                assignmentRepository.deleteById(publishedAssignment.getId());
            }
            if (student != null) {
                studentRepository.deleteById(student.getId());
            }
            if (section1 != null) {
                sectionRepository.deleteById(section1.getId());
            }
            if (section2 != null) {
                sectionRepository.deleteById(section2.getId());
            }
            if (batch != null) {
                batchRepository.deleteById(batch.getId());
            }
            if (teacher != null) {
                teacherRepository.deleteById(teacher.getId());
            }
            if (language != null) {
                languageRepository.deleteById(language.getId());
            }
            if (studentUser != null) {
                userRepository.deleteById(studentUser.getId());
            }
            if (teacherUser != null) {
                userRepository.deleteById(teacherUser.getId());
            }
        });
    }

    @Test
    void getTeacherAssignments_allFilter_returnsAllAssignmentsWithSectionIds() throws Exception {
        mockMvc.perform(get("/api/assignments")
                .param("page", "0")
                .param("size", "50")
                .header("Authorization", "Bearer " + teacherToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(2)))
            .andExpect(jsonPath("$.content[?(@.id == " + draftAssignment.getId() + ")].sectionIds[*]",
                containsInAnyOrder(section1.getId().intValue())))
            .andExpect(jsonPath("$.content[?(@.id == " + publishedAssignment.getId() + ")].sectionIds[*]",
                containsInAnyOrder(section1.getId().intValue(), section2.getId().intValue())));
    }

    @Test
    void getTeacherAssignments_draftFilter_returnsDraftWithSectionIds() throws Exception {
        mockMvc.perform(get("/api/assignments")
                .param("page", "0")
                .param("size", "50")
                .param("status", "DRAFT")
                .header("Authorization", "Bearer " + teacherToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andExpect(jsonPath("$.content[0].id").value(draftAssignment.getId()))
            .andExpect(jsonPath("$.content[0].status").value("DRAFT"))
            .andExpect(jsonPath("$.content[0].sectionIds", containsInAnyOrder(section1.getId().intValue())));
    }

    @Test
    void getTeacherAssignments_publishedFilter_returnsPublishedWithSectionIds() throws Exception {
        mockMvc.perform(get("/api/assignments")
                .param("page", "0")
                .param("size", "50")
                .param("status", "PUBLISHED")
                .header("Authorization", "Bearer " + teacherToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content", hasSize(1)))
            .andExpect(jsonPath("$.content[0].id").value(publishedAssignment.getId()))
            .andExpect(jsonPath("$.content[0].status").value("PUBLISHED"))
            .andExpect(jsonPath("$.content[0].sectionIds",
                containsInAnyOrder(section1.getId().intValue(), section2.getId().intValue())));
    }

    @Test
    void getStudentAssignments_returnsPublishedAssignmentsInStudentSectionWithSectionIds() throws Exception {
        mockMvc.perform(get("/api/assignments/student")
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id").value(publishedAssignment.getId()))
            .andExpect(jsonPath("$[0].status").value("PUBLISHED"))
            .andExpect(jsonPath("$[0].submissionStatus").value("PENDING"))
            .andExpect(jsonPath("$[0].sectionIds",
                containsInAnyOrder(section1.getId().intValue(), section2.getId().intValue())));
    }

    @Test
    void getAssignmentById_returnsSectionIdsForTeacherAndStudent() throws Exception {
        mockMvc.perform(get("/api/assignments/{id}", draftAssignment.getId())
                .header("Authorization", "Bearer " + teacherToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sectionIds", containsInAnyOrder(section1.getId().intValue())));

        mockMvc.perform(get("/api/assignments/{id}", publishedAssignment.getId())
                .header("Authorization", "Bearer " + studentToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.sectionIds",
                containsInAnyOrder(section1.getId().intValue(), section2.getId().intValue())));
    }

    @Test
    void assignmentServiceReadMethods_mapLazySectionsWithinServiceTransaction() {
        authenticateAs("lazy.teacher@test.com", "ROLE_TEACHER");
        Page<AssignmentDTO> teacherPage = assignmentService.getTeacherAssignments(null, null, PageRequest.of(0, 50));
        assertEquals(2, teacherPage.getTotalElements());
        AssignmentDTO publishedDto = teacherPage.getContent().stream()
            .filter(dto -> dto.id().equals(publishedAssignment.getId()))
            .findFirst()
            .orElseThrow();
        assertEquals(2, publishedDto.sectionIds().size());
        assertTrue(publishedDto.sectionIds().containsAll(List.of(section1.getId(), section2.getId())));

        AssignmentDTO byIdDto = assignmentService.getById(draftAssignment.getId());
        assertEquals(List.of(section1.getId()), byIdDto.sectionIds());

        authenticateAs("lazy.student@test.com", "ROLE_STUDENT");
        List<AssignmentWithStatusDTO> studentList = assignmentService.getStudentAssignments();
        assertEquals(1, studentList.size());
        assertEquals(2, studentList.get(0).sectionIds().size());
        assertTrue(studentList.get(0).sectionIds().containsAll(List.of(section1.getId(), section2.getId())));
    }

    private void authenticateAs(String email, String role) {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(email, null, List.of(new SimpleGrantedAuthority(role)))
        );
    }

    private String obtainToken(String email) throws Exception {
        String payload = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode node = objectMapper.readTree(result.getResponse().getContentAsString());
        return node.get("token").asText();
    }
}
