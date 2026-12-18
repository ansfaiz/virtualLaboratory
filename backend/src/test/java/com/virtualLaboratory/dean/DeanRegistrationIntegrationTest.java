package com.virtualLaboratory.dean;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.entities.academics.Student;
import com.virtualLaboratory.entities.academics.Teacher;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.DepartmentRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.NotificationRepository;
import com.virtualLaboratory.repository.StudentRepository;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DeanRegistrationIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;
    @Autowired private NotificationRepository notificationRepository;

    private College collegeA;
    private College collegeB;
    private Department deptA;
    private Department deptB;
    private Batch existingBatchA;
    private Batch batchB;
    private String deanAToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            User ga = new User();
            ga.setFullName("DeanReg GA");
            ga.setEmail("deanreg.ga@test.com");
            ga.setPassword(passwordEncoder.encode(PASSWORD));
            ga.setRole(User.Role.GLOBAL_ADMIN);
            ga.setAccountStatus(User.AccountStatus.ACTIVE);
            ga = userRepository.save(ga);

            collegeA = createCollege("College A", "DEANREG-A", "a@deanreg.edu", ga);
            collegeB = createCollege("College B", "DEANREG-B", "b@deanreg.edu", ga);

            deptA = createDepartment(collegeA, "Computer Science", "CSE");
            deptB = createDepartment(collegeB, "Computer Science", "CSE");

            existingBatchA = createBatch(collegeA, "Batch-2026-A", 2026);
            batchB = createBatch(collegeB, "Batch-2026-B", 2026);

            createDean(collegeA, "dean.a@deanreg.edu", "Dean A", ga);
            createDean(collegeB, "dean.b@deanreg.edu", "Dean B", ga);
        });

        deanAToken = obtainToken("dean.a@deanreg.edu");
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            notificationRepository.deleteAll();
            studentRepository.deleteAll();
            teacherRepository.deleteAll();
            batchRepository.deleteAll();
            deanAppointmentRepository.deleteAll();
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
    void deanRegistrationQueue_approveStudentExistingAndInlineBatch_approveTeacherWithoutBatch_andCrossCollegeIsolation() throws Exception {
        Long student1Id = registerPublic("Student One", "s1@a.edu", collegeA.getId(), deptA.getId(), "STUDENT", "ROLL-1", null);
        Long student2Id = registerPublic("Student Two", "s2@a.edu", collegeA.getId(), deptA.getId(), "STUDENT", "ROLL-2", null);
        Long teacherId  = registerPublic("Teacher One", "t1@a.edu", collegeA.getId(), deptA.getId(), "TEACHER", null, "EMP-1");
        Long studentBId = registerPublic("Student B",   "sb@b.edu", collegeB.getId(), deptB.getId(), "STUDENT", "ROLL-B", null);

        // List pending registrations scoped to College A only
        mockMvc.perform(get("/api/dean/registrations")
                .param("status", "PENDING_APPROVAL")
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].id", hasItem(student1Id.intValue())))
            .andExpect(jsonPath("$.content[*].id", hasItem(teacherId.intValue())));

        // Cross-college user returns 404
        mockMvc.perform(put("/api/dean/registrations/" + studentBId + "/approve")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("existingBatchId", existingBatchA.getId()))))
            .andExpect(status().isNotFound());

        // Cross-college batch returns 404
        mockMvc.perform(put("/api/dean/registrations/" + student1Id + "/approve")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("existingBatchId", batchB.getId()))))
            .andExpect(status().isNotFound());

        // Approve Student 1 with existing batch
        mockMvc.perform(put("/api/dean/registrations/" + student1Id + "/approve")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("existingBatchId", existingBatchA.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
            .andExpect(jsonPath("$.batchId").value(existingBatchA.getId()));

        // Approve Student 2 with inline created batch
        mockMvc.perform(put("/api/dean/registrations/" + student2Id + "/approve")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "createBatch", Map.of("name", "Batch-Inline", "year", 2027, "startDate", "2027-01-10")
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
            .andExpect(jsonPath("$.batchId").isNumber());

        // Teacher approval rejects batch payload per DEC-04 (400), succeeds without batch
        mockMvc.perform(put("/api/dean/registrations/" + teacherId + "/approve")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("existingBatchId", existingBatchA.getId()))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/dean/registrations/" + teacherId + "/approve")
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("ACTIVE"))
            .andExpect(jsonPath("$.batchId").doesNotExist());

        // Verify EmailReservation transitioned to ACTIVE_USER
        assertEquals(EmailReservation.Status.ACTIVE_USER, reservationRepository.findByEmail("s1@a.edu").orElseThrow().getStatus());
        assertEquals(EmailReservation.Status.ACTIVE_USER, reservationRepository.findByEmail("t1@a.edu").orElseThrow().getStatus());
    }

    @Test
    void rejectRetainsRejectedClaim_andZeroHistoryPurgeReleasesEmail_whileHistoryProtectsAgainstPurge() throws Exception {
        Long studentId = registerPublic("Rejected Stu", "rej@a.edu", collegeA.getId(), deptA.getId(), "STUDENT", "ROLL-REJ", null);

        mockMvc.perform(put("/api/dean/registrations/" + studentId + "/reject")
                .header("Authorization", "Bearer " + deanAToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("reason", "Invalid student ID card"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Invalid student ID card"));

        assertEquals(EmailReservation.Status.REJECTED_USER, reservationRepository.findByEmail("rej@a.edu").orElseThrow().getStatus());

        // Re-registration with same email is blocked while rejected stub exists
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Retry Stu",
                    "email", "rej@a.edu",
                    "password", PASSWORD,
                    "collegeId", collegeA.getId(),
                    "departmentId", deptA.getId(),
                    "accountType", "STUDENT",
                    "rollNumber", "ROLL-REJ-2"
                ))))
            .andExpect(status().isConflict());

        // Purge zero-history rejected stub -> 204 & releases email reservation
        mockMvc.perform(delete("/api/dean/registrations/" + studentId)
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isNoContent());
        assertFalse(reservationRepository.findByEmail("rej@a.edu").isPresent());

        // Email can now be re-registered
        registerPublic("Reborn Stu", "rej@a.edu", collegeA.getId(), deptA.getId(), "STUDENT", "ROLL-REJ-NEW", null);

        // History-protected user cannot be purged (409)
        Long reviewerId = registerPublic("Reviewer Teacher", "rev@a.edu", collegeA.getId(), deptA.getId(), "TEACHER", null, "EMP-REV");
        transactionTemplate.executeWithoutResult(status -> {
            User rev = userRepository.findById(reviewerId).orElseThrow();
            rev.setAccountStatus(User.AccountStatus.REJECTED);
            userRepository.save(rev);
            User other = userRepository.findByEmail("rej@a.edu");
            other.setReviewedBy(rev);
            userRepository.save(other);
        });
        mockMvc.perform(delete("/api/dean/registrations/" + reviewerId)
                .header("Authorization", "Bearer " + deanAToken))
            .andExpect(status().isConflict());
    }

    @Test
    void concurrentApproveAndRejectRace_commitsExactlyOneAndRejectsOtherWith409() throws Exception {
        Long pendingId = registerPublic("Race Stu", "race.stu@a.edu", collegeA.getId(), deptA.getId(), "STUDENT", "ROLL-RACE", null);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        String approveBody = objectMapper.writeValueAsString(Map.of("existingBatchId", existingBatchA.getId()));
        String rejectBody = objectMapper.writeValueAsString(Map.of("reason", "Race rejection"));

        Future<Integer> approveFuture = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/dean/registrations/" + pendingId + "/approve")
                    .header("Authorization", "Bearer " + deanAToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(approveBody))
                .andReturn().getResponse().getStatus();
        });
        Future<Integer> rejectFuture = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/dean/registrations/" + pendingId + "/reject")
                    .header("Authorization", "Bearer " + deanAToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(rejectBody))
                .andReturn().getResponse().getStatus();
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(approveFuture.get(15, TimeUnit.SECONDS), rejectFuture.get(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "Outcomes: " + statuses);
        assertEquals(1, statuses.stream().filter(s -> s == 409).count(), "Outcomes: " + statuses);
        User finalUser = userRepository.findById(pendingId).orElseThrow();
        assertNotNull(finalUser.getReviewedAt());
    }

    private Long registerPublic(String name, String email, Long colId, Long deptId, String type, String roll, String emp) throws Exception {
        Map<String, Object> body = new java.util.HashMap<>();
        body.put("name", name);
        body.put("email", email);
        body.put("password", PASSWORD);
        body.put("collegeId", colId);
        body.put("departmentId", deptId);
        body.put("accountType", type);
        if (roll != null) body.put("rollNumber", roll);
        if (emp != null) body.put("employeeId", emp);

        MvcResult result = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn();
        return ((Number) objectMapper.readValue(result.getResponse().getContentAsString(), Map.class).get("userId")).longValue();
    }

    private College createCollege(String name, String code, String email, User ga) {
        College c = new College();
        c.setName(name);
        c.setCode(code);
        c.setOfficialEmail(email);
        c.setStatus(College.Status.ACTIVE);
        c.setApprovedBy(ga);
        c.setApprovedAt(Instant.now());
        return collegeRepository.save(c);
    }

    private Department createDepartment(College col, String name, String code) {
        Department d = new Department();
        d.setCollege(col);
        d.setName(name);
        d.setCode(code);
        d.setActive(true);
        return departmentRepository.save(d);
    }

    private Batch createBatch(College col, String name, int year) {
        Batch b = new Batch();
        b.setCollege(col);
        b.setName(name);
        b.setYear(year);
        b.setStartDate(LocalDate.of(year, 1, 1));
        return batchRepository.save(b);
    }

    private void createDean(College col, String email, String name, User ga) {
        User u = new User();
        u.setCollege(col);
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(User.Role.DEAN);
        u.setAccountStatus(User.AccountStatus.ACTIVE);
        u.setTokenVersion(0);
        u = userRepository.save(u);
        emailReservationService.claimForUser(email, u.getId(), EmailReservation.Status.ACTIVE_USER);
        DeanAppointment da = new DeanAppointment();
        da.setCollege(col);
        da.setUser(u);
        da.setDesignation("Dean");
        da.setActive(true);
        da.setAppointedBy(ga);
        da.setAppointedAt(Instant.now());
        deanAppointmentRepository.save(da);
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
