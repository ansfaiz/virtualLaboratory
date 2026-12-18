package com.virtualLaboratory.onboarding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RegistrationLifecycleIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;
    @Autowired private NotificationRepository notificationRepository;

    private College activeCollegeA;
    private College activeCollegeB;
    private College suspendedCollege;
    private Department activeDeptA;
    private Department inactiveDeptA;
    private Department activeDeptB;
    private User deanUserA;

    @BeforeEach
    void setUp() {
        transactionTemplate.executeWithoutResult(status -> {
            User ga = new User();
            ga.setFullName("Reg GA");
            ga.setEmail("reg.ga@test.com");
            ga.setPassword(passwordEncoder.encode(PASSWORD));
            ga.setRole(User.Role.GLOBAL_ADMIN);
            ga.setAccountStatus(User.AccountStatus.ACTIVE);
            ga = userRepository.save(ga);

            activeCollegeA = createCollege("Alpha Tech", "ALPHA-REG", "alpha@reg.edu", College.Status.ACTIVE, ga);
            activeCollegeB = createCollege("Beta Tech", "BETA-REG", "beta@reg.edu", College.Status.ACTIVE, ga);
            suspendedCollege = createCollege("Gamma Suspended", "GAMMA-SUSP", "gamma@reg.edu", College.Status.SUSPENDED, ga);

            deanUserA = createUser("dean.reg@test.com", "Dean Reg", User.Role.DEAN, activeCollegeA, User.AccountStatus.ACTIVE);
            DeanAppointment da = new DeanAppointment();
            da.setCollege(activeCollegeA);
            da.setUser(deanUserA);
            da.setDesignation("Dean");
            da.setActive(true);
            da.setAppointedBy(ga);
            da.setAppointedAt(Instant.now());
            deanAppointmentRepository.save(da);

            activeDeptA = createDepartment(activeCollegeA, "Computer Science", "CSE", true);
            inactiveDeptA = createDepartment(activeCollegeA, "Archived Dept", "ARC", false);
            activeDeptB = createDepartment(activeCollegeB, "Computer Science", "CSE", true);
        });
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            notificationRepository.deleteAll();
            studentRepository.deleteAll();
            teacherRepository.deleteAll();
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
    void publicCollegeAndDepartmentLookup_filtersActiveOnlyAndReturns404ForSuspended() throws Exception {
        mockMvc.perform(get("/api/colleges/approved").param("q", "Alpha"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].code", hasItem("ALPHA-REG")))
            .andExpect(jsonPath("$.content[*].code", not(hasItem("GAMMA-SUSP"))));

        mockMvc.perform(get("/api/colleges/" + activeCollegeA.getId() + "/departments"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].code", hasItem("CSE")))
            .andExpect(jsonPath("$[*].code", not(hasItem("ARC"))));

        mockMvc.perform(get("/api/colleges/" + suspendedCollege.getId() + "/departments"))
            .andExpect(status().isNotFound());
    }

    @Test
    void publicRegistration_studentAndTeacher_enforcesCollegeScopedIdsAndBlocksPrivilegeEscalation() throws Exception {
        // Student registration in College A
        String studentA = objectMapper.writeValueAsString(Map.of(
            "name", "Alice Student",
            "email", "alice.student@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", activeDeptA.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026CSE001"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(studentA))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountStatus").value("PENDING_APPROVAL"))
            .andExpect(jsonPath("$.accountType").value("STUDENT"))
            .andExpect(jsonPath("$.token").doesNotExist());

        // Same rollNumber in College B succeeds (college-scoped uniqueness per DEC-06)
        String studentB = objectMapper.writeValueAsString(Map.of(
            "name", "Bob Student",
            "email", "bob.student@beta.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeB.getId(),
            "departmentId", activeDeptB.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026CSE001"
        ));
        mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(studentB))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountStatus").value("PENDING_APPROVAL"));

        // Duplicate rollNumber within College A returns 409
        String dupRollA = objectMapper.writeValueAsString(Map.of(
            "name", "Other Student",
            "email", "other.student@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", activeDeptA.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026cse001"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(dupRollA))
            .andExpect(status().isConflict());

        // Teacher registration with Employee ID + optional Designation (no Batch field per DEC-04)
        String teacherA = objectMapper.writeValueAsString(Map.of(
            "name", "Prof Ada",
            "email", "ada.prof@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", activeDeptA.getId(),
            "accountType", "TEACHER",
            "employeeId", "EMP-101",
            "designation", "Associate Professor"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(teacherA))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accountStatus").value("PENDING_APPROVAL"))
            .andExpect(jsonPath("$.accountType").value("TEACHER"));

        // Inactive department & cross-college department rejected (400)
        String inactiveDeptBody = objectMapper.writeValueAsString(Map.of(
            "name", "Charlie",
            "email", "charlie@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", inactiveDeptA.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026ARC001"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(inactiveDeptBody))
            .andExpect(status().isBadRequest());

        String crossCollegeDeptBody = objectMapper.writeValueAsString(Map.of(
            "name", "Delta",
            "email", "delta@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", activeDeptB.getId(),
            "accountType", "STUDENT",
            "rollNumber", "2026CROSS01"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(crossCollegeDeptBody))
            .andExpect(status().isBadRequest());

        // GLOBAL_ADMIN / DEAN escalation rejected (400)
        String adminAttempt = objectMapper.writeValueAsString(Map.of(
            "name", "Rogue Admin",
            "email", "rogue@alpha.edu",
            "password", PASSWORD,
            "collegeId", activeCollegeA.getId(),
            "departmentId", activeDeptA.getId(),
            "accountType", "GLOBAL_ADMIN",
            "employeeId", "EMP-999"
        ));
        mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(adminAttempt))
            .andExpect(status().isBadRequest());

        assertTrue(reservationRepository.findByEmail("alice.student@alpha.edu").isPresent());
    }

    @Test
    void loginStatusGate_verifiesPasswordBeforeDisclosingStructuredErrorCodes() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            createUser("pending.gate@test.com", "Pending", User.Role.STUDENT, activeCollegeA, User.AccountStatus.PENDING_APPROVAL);
            User rejected = createUser("rejected.gate@test.com", "Rejected", User.Role.STUDENT, activeCollegeA, User.AccountStatus.REJECTED);
            rejected.setRejectionReason("Incomplete roll number");
            userRepository.save(rejected);
            createUser("inactive.gate@test.com", "Inactive", User.Role.TEACHER, activeCollegeA, User.AccountStatus.INACTIVE);
            createUser("susp.gate@test.com", "Suspended", User.Role.STUDENT, suspendedCollege, User.AccountStatus.ACTIVE);
        });

        // Wrong password on PENDING account -> generic 401 with NO code leakage
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "pending.gate@test.com", "password", "WrongPass99"))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").doesNotExist())
            .andExpect(jsonPath("$.message").value("Invalid email or password"));

        // Valid password on PENDING -> ACCOUNT_PENDING_APPROVAL
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "pending.gate@test.com", "password", PASSWORD))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("ACCOUNT_PENDING_APPROVAL"));

        // Valid password on REJECTED -> ACCOUNT_REJECTED + rejectionReason
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "rejected.gate@test.com", "password", PASSWORD))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("ACCOUNT_REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Incomplete roll number"));

        // Valid password on INACTIVE -> ACCOUNT_INACTIVE
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "inactive.gate@test.com", "password", PASSWORD))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));

        // Valid password on SUSPENDED college -> COLLEGE_SUSPENDED
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "susp.gate@test.com", "password", PASSWORD))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("COLLEGE_SUSPENDED"));
    }

    private College createCollege(String name, String code, String email, College.Status status, User approvedBy) {
        College c = new College();
        c.setName(name);
        c.setCode(code);
        c.setOfficialEmail(email);
        c.setStatus(status);
        c.setApprovedBy(approvedBy);
        c.setApprovedAt(Instant.now());
        return collegeRepository.save(c);
    }

    private Department createDepartment(College col, String name, String code, boolean active) {
        Department d = new Department();
        d.setCollege(col);
        d.setName(name);
        d.setCode(code);
        d.setActive(active);
        return departmentRepository.save(d);
    }

    private User createUser(String email, String name, User.Role role, College col, User.AccountStatus status) {
        User u = new User();
        u.setCollege(col);
        u.setFullName(name);
        u.setEmail(email);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(role);
        u.setAccountStatus(status);
        u.setTokenVersion(0);
        User saved = userRepository.save(u);
        emailReservationService.claimForUser(email, saved.getId(), EmailReservationService.mapUserStatus(status));
        return saved;
    }
}
