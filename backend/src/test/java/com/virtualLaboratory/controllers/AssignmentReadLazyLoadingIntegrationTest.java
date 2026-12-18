package com.virtualLaboratory.controllers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.dto.assignment.AssignmentDTO;
import com.virtualLaboratory.dto.assignment.AssignmentWithStatusDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academicStructureEntities.Section;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.entities.codingLaboratoryEntities.Assignment;
import com.virtualLaboratory.entities.codingLaboratoryEntities.AssignmentSection;
import com.virtualLaboratory.entities.codingLaboratoryEntities.ProgrammingLanguage;
import com.virtualLaboratory.repository.AssignmentRepository;
import com.virtualLaboratory.repository.AssignmentSectionRepository;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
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
import java.time.LocalDate;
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

@SpringBootTest
@AutoConfigureMockMvc
class AssignmentReadLazyLoadingIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AssignmentService assignmentService;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private SectionRepository sectionRepository;
    @Autowired private ProgrammingLanguageRepository languageRepository;
    @Autowired private AssignmentRepository assignmentRepository;
    @Autowired private AssignmentSectionRepository assignmentSectionRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private TransactionTemplate transactionTemplate;

    private User gaUser;
    private College college;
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
            gaUser = new User();
            gaUser.setEmail("lazy.ga@test.com");
            gaUser.setFullName("Lazy GA");
            gaUser.setPassword(passwordEncoder.encode(PASSWORD));
            gaUser.setRole(User.Role.GLOBAL_ADMIN);
            gaUser.setAccountStatus(User.AccountStatus.ACTIVE);
            gaUser = userRepository.save(gaUser);

            college = new College();
            college.setName("Lazy College");
            college.setCode("LAZY-1");
            college.setOfficialEmail("lazy@college.edu");
            college.setStatus(College.Status.ACTIVE);
            college.setApprovedBy(gaUser);
            college.setApprovedAt(Instant.now());
            college = collegeRepository.save(college);

            Department department = new Department();
            department.setCollege(college);
            department.setName("Lazy CS");
            department.setCode("LAZY-CS");
            department.setActive(true);
            department = departmentRepository.save(department);

            teacherUser = new User();
            teacherUser.setCollege(college);
            teacherUser.setEmail("lazy.teacher@test.com");
            teacherUser.setFullName("Lazy Teacher");
            teacherUser.setPassword(passwordEncoder.encode(PASSWORD));
            teacherUser.setRole(User.Role.TEACHER);
            teacherUser.setAccountStatus(User.AccountStatus.ACTIVE);
            teacherUser = userRepository.save(teacherUser);

            teacher = new Teacher();
            teacher.setUser(teacherUser);
            teacher.setCollege(college);
            teacher.setDepartment(department);
            teacher.setEmployeeId("EMP-LAZY-1");
            teacher = teacherRepository.save(teacher);

            batch = new Batch();
            batch.setCollege(college);
            batch.setName("Lazy-Batch-2026");
            batch.setYear(2026);
            batch.setStartDate(LocalDate.of(2026, 1, 1));
            batch = batchRepository.save(batch);

            section1 = new Section();
            section1.setCollege(college);
            section1.setName("Sec-1");
            section1.setBatch(batch);
            section1.setTeacher(teacher);
            section1 = sectionRepository.save(section1);

            section2 = new Section();
            section2.setCollege(college);
            section2.setName("Sec-2");
            section2.setBatch(batch);
            section2.setTeacher(teacher);
            section2 = sectionRepository.save(section2);

            studentUser = new User();
            studentUser.setCollege(college);
            studentUser.setEmail("lazy.student@test.com");
            studentUser.setFullName("Lazy Student");
            studentUser.setPassword(passwordEncoder.encode(PASSWORD));
            studentUser.setRole(User.Role.STUDENT);
            studentUser.setAccountStatus(User.AccountStatus.ACTIVE);
            studentUser = userRepository.save(studentUser);

            student = new Student();
            student.setUser(studentUser);
            student.setCollege(college);
            student.setDepartment(department);
            student.setRollNumber("ROLL-LAZY-1");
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
            draftAssignment.setCollege(college);
            draftAssignment.setTitle("Draft Linked List");
            draftAssignment.setDescription("Draft problem description");
            draftAssignment.setStarterCode("class Main {}");
            draftAssignment.setLanguage(language);
            draftAssignment.setTeacher(teacher);
            draftAssignment.setDueDate(Instant.now().plus(7, ChronoUnit.DAYS));
            draftAssignment.setMaxScore(100);
            draftAssignment.setStatus(Assignment.Status.DRAFT);
            draftAssignment = assignmentRepository.save(draftAssignment);
            saveLink(draftAssignment, section1);

            publishedAssignment = new Assignment();
            publishedAssignment.setCollege(college);
            publishedAssignment.setTitle("Published Binary Tree");
            publishedAssignment.setDescription("Published problem description");
            publishedAssignment.setStarterCode("class Tree {}");
            publishedAssignment.setLanguage(language);
            publishedAssignment.setTeacher(teacher);
            publishedAssignment.setDueDate(Instant.now().plus(14, ChronoUnit.DAYS));
            publishedAssignment.setMaxScore(150);
            publishedAssignment.setStatus(Assignment.Status.PUBLISHED);
            publishedAssignment = assignmentRepository.save(publishedAssignment);
            saveLink(publishedAssignment, section1);
            saveLink(publishedAssignment, section2);
        });

        teacherToken = obtainToken("lazy.teacher@test.com");
        studentToken = obtainToken("lazy.student@test.com");
    }

    private void saveLink(Assignment a, Section s) {
        AssignmentSection link = new AssignmentSection();
        link.setCollege(college);
        link.setAssignment(a);
        link.setSection(s);
        assignmentSectionRepository.save(link);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
        transactionTemplate.executeWithoutResult(status -> {
            assignmentSectionRepository.deleteAll();
            assignmentRepository.deleteAll();
            studentRepository.deleteAll();
            sectionRepository.deleteAll();
            batchRepository.deleteAll();
            teacherRepository.deleteAll();
            departmentRepository.deleteAll();
            languageRepository.deleteAll();
            userRepository.findAll().stream()
                .filter(u -> u.getCollege() != null)
                .forEach(userRepository::delete);
            collegeRepository.deleteAll();
            userRepository.deleteAll();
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
