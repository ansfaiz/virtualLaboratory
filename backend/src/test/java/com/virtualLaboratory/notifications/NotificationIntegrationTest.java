package com.virtualLaboratory.notifications;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.Notification;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.entities.academicStructureEntities.Batch;
import com.virtualLaboratory.entities.academicStructureEntities.Department;
import com.virtualLaboratory.repository.BatchRepository;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class NotificationIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private NotificationPort notificationPort;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRequestRepository requestRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private BatchRepository batchRepository;
    @Autowired private StudentRepository studentRepository;
    @Autowired private TeacherRepository teacherRepository;
    @Autowired private CoordinatorAppointmentRepository coordinatorAppointmentRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;

    private String gaToken;
    private Long gaId;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            User ga = new User();
            ga.setFullName("Notif GA");
            ga.setEmail("notif.ga@test.com");
            ga.setPassword(passwordEncoder.encode(PASSWORD));
            ga.setRole(User.Role.GLOBAL_ADMIN);
            ga.setAccountStatus(User.AccountStatus.ACTIVE);
            ga = userRepository.save(ga);
            gaId = ga.getId();
            emailReservationService.claimForUser("notif.ga@test.com", ga.getId(), EmailReservation.Status.ACTIVE_USER);
        });
        gaToken = obtainToken("notif.ga@test.com");
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            notificationRepository.deleteAll();
            coordinatorAppointmentRepository.deleteAll();
            studentRepository.deleteAll();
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
    void onboardingMilestonesPublishIdempotentNotifications_andApiEnforcesStrictOwnership() throws Exception {
        // 1. College approval publishes COLLEGE_APPROVED to new Dean
        CollegeRegistrationRequest req = new CollegeRegistrationRequest();
        req.setCollegeName("Notif College");
        req.setCollegeCode("NOTIF-C");
        req.setOfficialEmail("office@notif.edu");
        req.setApplicantName("Notif Dean");
        req.setApplicantEmail("dean@notif.edu");
        req.setApplicantPasswordHash(passwordEncoder.encode(PASSWORD));
        req.setStatus(CollegeRegistrationRequest.Status.PENDING);
        req.setExpiresAt(Instant.now().plus(10, ChronoUnit.DAYS));
        req = requestRepository.save(req);
        emailReservationService.claimForCollegeRequest("dean@notif.edu", req.getId(), req.getExpiresAt());

        MvcResult colRes = mockMvc.perform(put("/api/admin/college-requests/" + req.getId() + "/approve")
                .header("Authorization", "Bearer " + gaToken))
            .andExpect(status().isOk())
            .andReturn();
        Long collegeId = ((Number) objectMapper.readValue(colRes.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        String deanToken = obtainToken("dean@notif.edu");
        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(1))
            .andExpect(jsonPath("$.items[0].eventType").value(NotificationEvent.COLLEGE_APPROVED));

        // 2. Dean creates Dept + Batch; Student registers -> Dean receives USER_REGISTRATION_SUBMITTED
        MvcResult deptRes = mockMvc.perform(post("/api/dean/departments")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "CS", "code", "CS"))))
            .andExpect(status().isCreated())
            .andReturn();
        Long deptId = ((Number) objectMapper.readValue(deptRes.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        MvcResult batchRes = mockMvc.perform(post("/api/batches")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("name", "B1", "year", 2026, "startDate", LocalDate.of(2026, 1, 1).toString()))))
            .andExpect(status().isCreated())
            .andReturn();
        Long batchId = ((Number) objectMapper.readValue(batchRes.getResponse().getContentAsString(), Map.class).get("id")).longValue();

        MvcResult stuRegRes = mockMvc.perform(post("/api/users")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "name", "Notif Student",
                    "email", "stu@notif.edu",
                    "password", PASSWORD,
                    "collegeId", collegeId,
                    "departmentId", deptId,
                    "accountType", "STUDENT",
                    "rollNumber", "ROLL-N1"
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Long stuId = ((Number) objectMapper.readValue(stuRegRes.getResponse().getContentAsString(), Map.class).get("userId")).longValue();

        // Approve student -> Student receives USER_REGISTRATION_APPROVED
        mockMvc.perform(put("/api/dean/registrations/" + stuId + "/approve")
                .header("Authorization", "Bearer " + deanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("existingBatchId", batchId))))
            .andExpect(status().isOk());

        String stuToken = obtainToken("stu@notif.edu");
        mockMvc.perform(get("/api/notifications")
                .header("Authorization", "Bearer " + stuToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(1))
            .andExpect(jsonPath("$.items[*].eventType", hasItem(NotificationEvent.USER_REGISTRATION_APPROVED)));

        // Dean has 2 unread notifications; cannot mark Student's notification read (404)
        List<Notification> stuNotifs = notificationRepository.findAll().stream()
            .filter(n -> n.getRecipientUserId().equals(stuId))
            .toList();
        Long stuNotifId = stuNotifs.get(0).getId();

        mockMvc.perform(put("/api/notifications/" + stuNotifId + "/read")
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isNotFound());

        // Dean marks all read -> unreadCount resets to 0
        mockMvc.perform(put("/api/notifications/read-all")
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unreadCount").value(0));

        // Student marks own notification read -> unreadCount resets to 0
        mockMvc.perform(put("/api/notifications/" + stuNotifId + "/read")
                .header("Authorization", "Bearer " + stuToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.read").value(true));

        // Idempotency key prevents duplicate notifications
        long before = notificationRepository.count();
        notificationPort.publish(new NotificationEvent(
            null, gaId, "TEST", "Title", "Body", "/global-admin", "idem-key-1"
        ));
        notificationPort.publish(new NotificationEvent(
            null, gaId, "TEST", "Title", "Body", "/global-admin", "idem-key-1"
        ));
        assertEquals(before + 1, notificationRepository.count());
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
