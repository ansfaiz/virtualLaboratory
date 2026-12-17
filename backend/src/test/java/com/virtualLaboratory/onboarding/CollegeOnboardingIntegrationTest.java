package com.virtualLaboratory.onboarding;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.CollegeRegistrationRequest;
import com.virtualLaboratory.entities.DeanAppointment;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationReconciliationService;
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
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
class CollegeOnboardingIntegrationTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRequestRepository requestRepository;
    @Autowired private DeanAppointmentRepository deanAppointmentRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;
    @Autowired private EmailReservationReconciliationService reconciliationService;

    private User globalAdmin;
    private String globalAdminToken;

    @BeforeEach
    void setUp() throws Exception {
        transactionTemplate.executeWithoutResult(status -> {
            globalAdmin = new User();
            globalAdmin.setEmail("ga.onboard@test.com");
            globalAdmin.setFullName("Global Admin");
            globalAdmin.setPassword(passwordEncoder.encode(PASSWORD));
            globalAdmin.setRole(User.Role.GLOBAL_ADMIN);
            globalAdmin.setAccountStatus(User.AccountStatus.ACTIVE);
            globalAdmin = userRepository.save(globalAdmin);
            emailReservationService.claimForUser(
                "ga.onboard@test.com", globalAdmin.getId(), EmailReservation.Status.ACTIVE_USER
            );
        });
        globalAdminToken = obtainToken("ga.onboard@test.com", PASSWORD);
    }

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
            deanAppointmentRepository.deleteAll();
            requestRepository.deleteAll();
            reservationRepository.deleteAll();
            userRepository.findAll().stream()
                .filter(u -> u.getCollege() != null)
                .forEach(userRepository::delete);
            collegeRepository.deleteAll();
            userRepository.deleteAll();
        });
    }

    @Test
    void registerApproveApprovedSelectorSuspendAndReactivateLifecycle() throws Exception {
        String regPayload = objectMapper.writeValueAsString(Map.of(
            "collegeName", "Horizon Institute",
            "collegeCode", "  hrz-01 ",
            "officialEmail", "Office@Horizon.edu",
            "websiteUrl", "https://horizon.edu",
            "address", "100 Campus Rd",
            "applicantName", "Dr. Maya Lin",
            "applicantEmail", "  Maya.Lin@Horizon.edu ",
            "applicantPassword", PASSWORD,
            "applicantDesignation", "Dean of Engineering"
        ));

        MvcResult regRes = mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(regPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.collegeCode").value("HRZ-01"))
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andExpect(jsonPath("$.expiresAt").isNotEmpty())
            .andReturn();

        Long requestId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("requestId").asLong();

        // Pending college must NOT appear in /api/colleges/approved
        mockMvc.perform(get("/api/colleges/approved"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].code", not(hasItem("HRZ-01"))));

        // Duplicate normalized applicantEmail -> 409
        mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Other College",
                    "collegeCode", "OTH-99",
                    "officialEmail", "other@oth.edu",
                    "applicantName", "Other",
                    "applicantEmail", "maya.lin@horizon.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isConflict());

        // Approve establishes College, DEAN User, DeanAppointment, and transfers EmailReservation
        MvcResult approveRes = mockMvc.perform(put("/api/admin/college-requests/" + requestId + "/approve")
                .header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.code").value("HRZ-01"))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.activeDean.deanEmail").value("maya.lin@horizon.edu"))
            .andReturn();

        Long collegeId = objectMapper.readTree(approveRes.getResponse().getContentAsString()).get("id").asLong();

        EmailReservation transferred = reservationRepository.findByEmail("maya.lin@horizon.edu").orElseThrow();
        assertEquals(EmailReservation.OwnerType.USER, transferred.getOwnerType());
        assertEquals(EmailReservation.Status.ACTIVE_USER, transferred.getStatus());

        // Approved college appears in public selector
        mockMvc.perform(get("/api/colleges/approved").param("q", "HRZ"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].code", hasItem("HRZ-01")));

        // Approved Dean can sign in and access /api/analytics/dean
        String deanToken = obtainToken("maya.lin@horizon.edu", PASSWORD);
        mockMvc.perform(get("/api/analytics/dean")
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.collegeName").value("Horizon Institute"));

        // Suspend invalidates existing Dean JWT and blocks login + approved selector
        mockMvc.perform(put("/api/admin/colleges/" + collegeId + "/suspend")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"suspensionReason\":\"Audit hold\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("SUSPENDED"));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + deanToken))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "maya.lin@horizon.edu", "password", PASSWORD))))
            .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/colleges/approved"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[*].code", not(hasItem("HRZ-01"))));

        // Reactivate restores Dean login and approved selector
        mockMvc.perform(put("/api/admin/colleges/" + collegeId + "/activate")
                .header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"));

        obtainToken("maya.lin@horizon.edu", PASSWORD);
    }

    @Test
    void concurrentDoubleApproval_allowsOnlyOneAndRejectsSecondWith409() throws Exception {
        MvcResult regRes = mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Concurrent College",
                    "collegeCode", "CONC-1",
                    "officialEmail", "conc@college.edu",
                    "applicantName", "Dean Conc",
                    "applicantEmail", "dean.conc@college.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Long requestId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("requestId").asLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<Integer> f1 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/admin/college-requests/" + requestId + "/approve")
                    .header("Authorization", "Bearer " + globalAdminToken))
                .andReturn().getResponse().getStatus();
        });
        Future<Integer> f2 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/admin/college-requests/" + requestId + "/approve")
                    .header("Authorization", "Bearer " + globalAdminToken))
                .andReturn().getResponse().getStatus();
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "Statuses: " + statuses);
        assertEquals(1, statuses.stream().filter(s -> s == 409).count(), "Statuses: " + statuses);
    }

    @Test
    void rejectReleasesReservationForReapplication() throws Exception {
        MvcResult regRes = mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Retry College",
                    "collegeCode", "RETRY-1",
                    "officialEmail", "retry@college.edu",
                    "applicantName", "Retry Dean",
                    "applicantEmail", "retry.dean@college.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Long requestId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("requestId").asLong();

        mockMvc.perform(put("/api/admin/college-requests/" + requestId + "/reject")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rejectionReason\":\"Incomplete code\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"));

        assertTrue(reservationRepository.findByEmail("retry.dean@college.edu").isEmpty());

        // Applicant can re-apply cleanly after rejection
        mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Retry College",
                    "collegeCode", "RETRY-1",
                    "officialEmail", "retry@college.edu",
                    "applicantName", "Retry Dean",
                    "applicantEmail", "retry.dean@college.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isCreated());
    }

    @Test
    void deanAppointmentLifecycle_revocationNoSilentRestoreTransferAndHistoryProtection() throws Exception {
        MvcResult regRes = mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Apex College",
                    "collegeCode", "APEX-1",
                    "officialEmail", "apex@college.edu",
                    "applicantName", "Dean One",
                    "applicantEmail", "dean1@apex.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Long requestId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("requestId").asLong();

        MvcResult appRes = mockMvc.perform(put("/api/admin/college-requests/" + requestId + "/approve")
                .header("Authorization", "Bearer " + globalAdminToken))
            .andExpect(status().isOk())
            .andReturn();
        JsonNode appJson = objectMapper.readTree(appRes.getResponse().getContentAsString());
        Long collegeId = appJson.get("id").asLong();
        Long dean1Id = appJson.get("activeDean").get("userId").asLong();

        String dean1Token = obtainToken("dean1@apex.edu", PASSWORD);

        // DEAN cannot access Global Admin Dean appointment/status controls (403)
        mockMvc.perform(put("/api/admin/deans/" + dean1Id + "/status")
                .header("Authorization", "Bearer " + dean1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isForbidden());

        // GLOBAL_ADMIN deactivates Dean -> ends active DeanAppointment + increments tokenVersion
        mockMvc.perform(put("/api/admin/deans/" + dean1Id + "/status")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":false}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("INACTIVE"));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + dean1Token))
            .andExpect(status().isUnauthorized());

        assertFalse(deanAppointmentRepository.existsByCollegeIdAndUserIdAndActiveTrue(collegeId, dean1Id));

        // Reactivating user account does NOT silently restore revoked DeanAppointment
        mockMvc.perform(put("/api/admin/deans/" + dean1Id + "/status")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\":true}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accountStatus").value("ACTIVE"));

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of("email", "dean1@apex.edu", "password", PASSWORD))))
            .andExpect(status().isUnauthorized());

        // Appoint / transfer replacement Dean -> creates active DeanAppointment
        mockMvc.perform(put("/api/admin/colleges/" + collegeId + "/dean/transfer")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "fullName", "Dean Two",
                    "email", "dean2@apex.edu",
                    "password", PASSWORD,
                    "designation", "Acting Dean"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.deanEmail").value("dean2@apex.edu"))
            .andExpect(jsonPath("$.active").value(true));

        String dean2Token = obtainToken("dean2@apex.edu", PASSWORD);

        // Historical appointment row preserved (2 rows total: 1 revoked, 1 active)
        List<DeanAppointment> history = deanAppointmentRepository.findByCollegeIdOrderByAppointedAtDesc(collegeId);
        assertEquals(2, history.size());

        // Dean Two cannot delete Dean One who has historical DeanAppointment (403 on DEAN or 409 historical protection)
        mockMvc.perform(delete("/api/users/" + dean1Id)
                .header("Authorization", "Bearer " + dean2Token))
            .andExpect(status().isForbidden());

        // Transfer back to Dean One revokes Dean Two's appointment & invalidates Dean Two's JWT immediately
        mockMvc.perform(put("/api/admin/colleges/" + collegeId + "/dean/transfer")
                .header("Authorization", "Bearer " + globalAdminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "existingUserId", dean1Id,
                    "designation", "Restored Dean"
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value(dean1Id))
            .andExpect(jsonPath("$.active").value(true));

        mockMvc.perform(get("/api/auth/me")
                .header("Authorization", "Bearer " + dean2Token))
            .andExpect(status().isUnauthorized());

        obtainToken("dean1@apex.edu", PASSWORD);
    }

    @Test
    void scheduledExpiryAndReconciliation_expiresStaleRequestsAndPreservesRejectedUserClaims() throws Exception {
        MvcResult regRes = mockMvc.perform(post("/api/colleges/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(Map.of(
                    "collegeName", "Stale College",
                    "collegeCode", "STALE-1",
                    "officialEmail", "stale@college.edu",
                    "applicantName", "Stale Dean",
                    "applicantEmail", "stale.dean@college.edu",
                    "applicantPassword", PASSWORD
                ))))
            .andExpect(status().isCreated())
            .andReturn();
        Long requestId = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("requestId").asLong();

        // Backdate expiresAt to trigger expiration
        transactionTemplate.executeWithoutResult(status -> {
            CollegeRegistrationRequest req = requestRepository.findById(requestId).orElseThrow();
            req.setExpiresAt(Instant.now().minus(1, ChronoUnit.HOURS));
            requestRepository.save(req);
        });

        int expired = reconciliationService.expireStalePendingRequests();
        assertEquals(1, expired);
        assertEquals(CollegeRegistrationRequest.Status.EXPIRED,
            requestRepository.findById(requestId).orElseThrow().getStatus());
        assertTrue(reservationRepository.findByEmail("stale.dean@college.edu").isEmpty());

        // REJECTED_USER claims must NOT be deleted by reconciliation
        transactionTemplate.executeWithoutResult(status -> {
            College col = new College();
            col.setName("Rec Col");
            col.setCode("REC-1");
            col.setOfficialEmail("rec@col.edu");
            col.setStatus(College.Status.ACTIVE);
            col.setApprovedBy(globalAdmin);
            col.setApprovedAt(Instant.now());
            col = collegeRepository.save(col);

            User rej = new User();
            rej.setCollege(col);
            rej.setFullName("Rejected Student");
            rej.setEmail("rejected.keep@col.edu");
            rej.setPassword(passwordEncoder.encode(PASSWORD));
            rej.setRole(User.Role.STUDENT);
            rej.setAccountStatus(User.AccountStatus.REJECTED);
            rej = userRepository.save(rej);
            emailReservationService.claimForUser("rejected.keep@col.edu", rej.getId(), EmailReservation.Status.REJECTED_USER);
        });

        EmailReservationReconciliationService.ReconciliationReport report = reconciliationService.reconcileReservations();
        assertNotNull(report);
        assertTrue(report.flaggedAnomalies().isEmpty());
        assertTrue(reservationRepository.findByEmail("rejected.keep@col.edu").isPresent());
    }

    private String obtainToken(String email, String password) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
