package com.virtualLaboratory.dean;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.NotificationRepository;
import com.virtualLaboratory.repository.TeacherRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.security.JwtService;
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

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DepartmentAndCoordinatorIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRequestRepository requestRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;
    @Autowired private NotificationRepository notificationRepository;

    private College college;
    private Department deptCse;
    private Department deptEce;
    private Batch batch1;
    private Batch batch2;
    private User teacher1User;
    private User teacher2User;
    private String gaToken;
    private String deanToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            User ga = new User();
            ga.setFullName("Coord GA");
            ga.setEmail("coord.ga@test.com");
            ga.setPassword(passwordEncoder.encode(PASSWORD));
            ga.setRole(User.Role.GLOBAL_ADMIN);
            ga.setAccountStatus(User.AccountStatus.ACTIVE);
            ga = userRepository.save(ga);

            college = new College();
            college.setName("Coord College");
            college.setCode("COORD-C");
            college.setOfficialEmail("coord@college.edu");
            college.setStatus(College.Status.ACTIVE);
            college.setApprovedBy(ga);
            college.setApprovedAt(Instant.now());
            college = collegeRepository.save(college);

            User dean = createUser("dean.coord@college.edu", "Dean Coord", User.Role.DEAN, college);
            DeanAppointment da = new DeanAppointment();
            da.setCollege(college);
            da.setUser(dean);
            da.setDesignation("Dean");
            da.setActive(true);
            da.setAppointedBy(ga);
            da.setAppointedAt(Instant.now());
            deanAppointmentRepository.save(da);

            deptCse = createDept("Computer Science", "CSE");
            deptEce = createDept("Electronics", "ECE");

            batch1 = createBatch("Batch-2026-A", 2026);
            batch2 = createBatch("Batch-2026-B", 2026);

            teacher1User = createUser("t1.coord@college.edu", "Teacher One", User.Role.TEACHER, college);
            createTeacherProfile(teacher1User, deptCse, "EMP-C1");
            teacher2User = createUser("t2.coord@college.edu", "Teacher Two", User.Role.TEACHER, college);
            createTeacherProfile(teacher2User, deptEce, "EMP-C2");
        });

        gaToken = obtainToken("coord.ga@test.com");
        deanToken = obtainToken("dean.coord@college.edu");
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            notificationRepository.deleteAll();
            coordinatorAppointmentRepository.deleteAll();
            teacherRepository.deleteAll();
            batchRepository.deleteAll();
            deanAppointmentRepository.deleteAll();
            requestRepository.deleteAll();
            departmentRepository.deleteAll();
            reservationRepository.deleteAll();
            userRepository.findAll().stream()
                .filter(u -> u.getCollege() != null)
                .forEach(userRepository::delete);
            collegeRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    @Test
    void collegeApprovalSeedsZeroDepartments_andDeanDepartmentCrudEnforcesDeleteProtectionAndDeactivation() throws Exception {
        // Register & approve new college -> verify 0 auto-seeded departments (DEC-08)
        CollegeRegistrationRequest req = new CollegeRegistrationRequest();
        req.setCollegeName("Zero Seed College");
        req.setCollegeCode("ZERO-SEED");
        req.setOfficialEmail("zero@seed.edu");
        req.setApplicantName("Zero Dean");
        req.setApplicantEmail("zerodean@seed.edu");
        req.setApplicantPasswordHash(passwordEncoder.encode(PASSWORD));
        req.setStatus(CollegeRegistrationRequest.Status.PENDING);
        req.setExpiresAt(Instant.now().plus(10, ChronoUnit.DAYS));
        req = requestRepository.save(req);
        emailReservationService.claimForCollegeRequest("zerodean@seed.edu", req.getId(), req.getExpiresAt());

        MvcResult approveRes = mockMvc.perform(put("/api/admin/college-requests/" + req.getId() + "/approve")
                .header("Authorization", "Bearer " + gaToken))
            .andExpect(status().isOk())
            .andReturn();
        Long zeroCollegeId = ((Number) objectMapper.readValue(approveRes.getResponse().getContentAsString(), Map.class).get("id")).longValue();
        assertEquals(0, departmentRepository.countByCollegeId(zeroCollegeId));

        // Dean creates, edits, deactivates, and deletes zero-history department
        MvcResult createDeptRes = mockMvc.perform(post("/api/dean/departments")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "Mechanical Engineering", "code", "mech"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.code").value("MECH"))
            .andReturn();
        Long mechId = ((Number) objectMapper.readValue(createDeptRes.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        mockMvc.perform(put("/api/dean/departments/" + mechId)
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "Mechanical Eng", "code", "ME"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("ME"));

        // Hard delete referenced deptCse -> 409 Conflict
        mockMvc.perform(delete("/api/dean/departments/" + deptCse.getId())
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isConflict());

        // Deactivate deptCse -> disappears from public department lookup; reactivate restores it
        mockMvc.perform(put("/api/dean/departments/" + deptCse.getId() + "/status")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("active", false))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/colleges/" + college.getId() + "/departments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].id", hasItem(deptEce.getId().intValue())))
            .andExpect(jsonPath("$[*].id", hasSize(2))); // ECE + ME only

        // Zero-history ME department can be deleted (204)
        mockMvc.perform(delete("/api/dean/departments/" + mechId)
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isNoContent());
    }

    @Test
    void batchScopedCoordinatorLifecycle_multiBatchPerTeacher_singleActivePerBatch_immediateRevocationAndSectionGuard() throws Exception {
        String preAppointTeacherToken = obtainToken("t1.coord@college.edu");

        // Appoint Teacher 1 (from CSE) to Batch 1 and Batch 2 (DEC-05: multi-batch across college)
        MvcResult app1Res = mockMvc.perform(post("/api/dean/coordinators/appoint")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("batchId", batch1.getId(), "teacherUserId", teacher1User.getId()))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.active").value(true))
            .andReturn();
        Long app1Id = ((Number) objectMapper.readValue(app1Res.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        mockMvc.perform(post("/api/dean/coordinators/appoint")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("batchId", batch2.getId(), "teacherUserId", teacher1User.getId()))))
            .andExpect(status().isCreated());

        // Pre-appointment token is immediately invalidated due to tokenVersion++
        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + preAppointTeacherToken))
            .andExpect(status().isUnauthorized());

        // Fresh login receives ROLE_TEACHER + coordBatchIds=[batch1, batch2]
        String coordToken = obtainToken("t1.coord@college.edu");
        List<Long> claimBatchIds = jwtService.extractCoordinatorBatchIds(coordToken);
        assertEquals(List.of(batch1.getId(), batch2.getId()), claimBatchIds);

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + coordToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.role").value("TEACHER"))
            .andExpect(jsonPath("$.coordinatorBatchIds", containsInAnyOrder(batch1.getId().intValue(), batch2.getId().intValue())));

        // Teacher retains normal TEACHER routes
        mockMvc.perform(get("/api/analytics/teacher")
                .header("Authorization", "Bearer " + coordToken))
            .andExpect(status().isOk());

        // SectionController write endpoints remain guarded (403) in Stage 3 even for active Coordinators
        mockMvc.perform(post("/api/sections")
                .header("Authorization", "Bearer " + coordToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Blocked Sec",
                    "batchId", batch1.getId(),
                    "teacherId", teacher1User.getId()
                ))))
            .andExpect(status().isForbidden());

        // 2nd active Coordinator on Batch 1 fails with 409 Conflict (uq_coord_active_batch)
        mockMvc.perform(post("/api/dean/coordinators/appoint")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("batchId", batch1.getId(), "teacherUserId", teacher2User.getId()))))
            .andExpect(status().isConflict());

        // Atomic reassign Batch 1 from Teacher 1 -> Teacher 2; Teacher 1's token fails immediately (401)
        mockMvc.perform(put("/api/dean/coordinators/batches/" + batch1.getId() + "/reassign")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("teacherUserId", teacher2User.getId(), "reason", "Rotation"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.teacherUserId").value(teacher2User.getId()));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + coordToken))
            .andExpect(status().isUnauthorized());

        // Teacher 1 re-authenticates -> now holds only [batch2]
        String t1AfterReassign = obtainToken("t1.coord@college.edu");
        assertEquals(List.of(batch2.getId()), jwtService.extractCoordinatorBatchIds(t1AfterReassign));

        // Teacher 2 now holds [batch1]
        String t2Token = obtainToken("t2.coord@college.edu");
        assertEquals(List.of(batch1.getId()), jwtService.extractCoordinatorBatchIds(t2Token));

        // Deactivating Teacher 2 revokes their active Batch 1 appointment and invalidates JWT; reactivation does not silently restore it
        mockMvc.perform(put("/api/users/" + teacher2User.getId() + "/status")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("active", false))))
            .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + t2Token))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/users/" + teacher2User.getId() + "/status")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("active", true))))
            .andExpect(status().isOk());
        String t2Reactivated = obtainToken("t2.coord@college.edu");
        assertTrue(jwtService.extractCoordinatorBatchIds(t2Reactivated).isEmpty());

        // Revoking Teacher 1's remaining Batch 2 appointment invalidates JWT immediately
        Long app2Id = coordinatorAppointmentRepository.findByCollegeIdWithDetails(college.getId()).stream()
            .filter(a -> a.isActive() && a.getBatch().getId().equals(batch2.getId()))
            .findFirst().orElseThrow().getId();
        mockMvc.perform(put("/api/dean/coordinators/" + app2Id + "/revoke")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Term ended"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + t1AfterReassign))
            .andExpect(status().isUnauthorized());
        assertTrue(app1Id != null);
    }

    private Department createDept(String name, String code) {
        Department d = new Department();
        d.setCollege(college);
        d.setName(name);
        d.setCode(code);
        d.setActive(true);
        return departmentRepository.save(d);
    }

    private Batch createBatch(String name, int year) {
        Batch b = new Batch();
        b.setCollege(college);
        b.setName(name);
        b.setYear(year);
        b.setStartDate(LocalDate.of(year, 1, 1));
        return batchRepository.save(b);
    }

    private User createUser(String email, String name, User.Role role, College col) {
        User u = new User();
        u.setCollege(col);
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setAccountStatus(User.AccountStatus.ACTIVE);
        u.setTokenVersion(0);
        u = userRepository.save(u);
        emailReservationService.claimForUser(email, u.getId(), EmailReservation.Status.ACTIVE_USER);
        return u;
    }

    private void createTeacherProfile(User user, Department dept, String empId) {
        Teacher t = new Teacher();
        t.setUser(user);
        t.setCollege(college);
        t.setDepartment(dept);
        t.setEmployeeId(empId);
        teacherRepository.save(t);
    }

    private String obtainToken(String email) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD))))
            .andExpect(status().isOk())
            .andReturn();
        return (String) objectMapper.readValue(res.getResponse().getContentAsString(), Map.class).get("token");
    }
}
