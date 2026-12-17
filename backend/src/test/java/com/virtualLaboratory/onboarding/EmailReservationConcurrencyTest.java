package com.virtualLaboratory.onboarding;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.ConflictException;
import com.virtualLaboratory.repository.CollegeRegistrationRequestRepository;
import com.virtualLaboratory.repository.CollegeRepository;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.junit.jupiter.api.AfterEach;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class EmailReservationConcurrencyTest {

    private static final String PASSWORD = "Password123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CollegeRepository collegeRepository;
    @Autowired private CollegeRegistrationRequestRepository requestRepository;
    @Autowired private EmailReservationRepository reservationRepository;
    @Autowired private EmailReservationService emailReservationService;

    @AfterEach
    void tearDown() {
        transactionTemplate.executeWithoutResult(status -> {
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
    void concurrentCollegeRegistrationsWithSameNormalizedEmail_commitExactlyOneAndRollBackOther() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        String body1 = objectMapper.writeValueAsString(Map.of(
            "collegeName", "Race College One",
            "collegeCode", "RACE-1",
            "officialEmail", "race1@college.edu",
            "applicantName", "Applicant One",
            "applicantEmail", "Shared.Dean@College.Edu",
            "applicantPassword", PASSWORD
        ));
        String body2 = objectMapper.writeValueAsString(Map.of(
            "collegeName", "Race College Two",
            "collegeCode", "RACE-2",
            "officialEmail", "race2@college.edu",
            "applicantName", "Applicant Two",
            "applicantEmail", "  shared.dean@college.edu ",
            "applicantPassword", PASSWORD
        ));

        Future<Integer> f1 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/colleges/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body1))
                .andReturn().getResponse().getStatus();
        });
        Future<Integer> f2 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/colleges/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body2))
                .andReturn().getResponse().getStatus();
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> outcomes = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, outcomes.stream().filter(s -> s == 201).count(), "Outcomes: " + outcomes);
        assertEquals(1, outcomes.stream().filter(s -> s == 409).count(), "Outcomes: " + outcomes);
        assertEquals(1, requestRepository.count(), "Rolled-back request must leave zero orphan rows");
        assertTrue(reservationRepository.findByEmail("shared.dean@college.edu").isPresent());
    }

    @Test
    void concurrentCollegeRequestVsUserClaimOnSameEmail_commitsExactlyOne() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        String regBody = objectMapper.writeValueAsString(Map.of(
            "collegeName", "Cross Claim College",
            "collegeCode", "CROSS-1",
            "officialEmail", "cross@college.edu",
            "applicantName", "Cross Dean",
            "applicantEmail", "cross.claim@test.edu",
            "applicantPassword", PASSWORD
        ));

        Future<Boolean> collegeResult = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            int status = mockMvc.perform(post("/api/colleges/register")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(regBody))
                .andReturn().getResponse().getStatus();
            return status == 201;
        });

        Future<Boolean> userClaimResult = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            try {
                transactionTemplate.executeWithoutResult(tx -> {
                    User ga = new User();
                    ga.setFullName("Race Admin");
                    ga.setEmail("cross.claim@test.edu");
                    ga.setPassword(passwordEncoder.encode(PASSWORD));
                    ga.setRole(User.Role.GLOBAL_ADMIN);
                    ga.setAccountStatus(User.AccountStatus.ACTIVE);
                    ga = userRepository.saveAndFlush(ga);
                    emailReservationService.claimForUser(
                        "cross.claim@test.edu", ga.getId(), EmailReservation.Status.ACTIVE_USER
                    );
                });
                return true;
            } catch (ConflictException ex) {
                return false;
            }
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        boolean cWin = collegeResult.get(15, TimeUnit.SECONDS);
        boolean uWin = userClaimResult.get(15, TimeUnit.SECONDS);
        pool.shutdown();

        assertTrue(cWin ^ uWin, "Exactly one competing registration path must commit");
        assertTrue(reservationRepository.findByEmail("cross.claim@test.edu").isPresent());
    }

    @Test
    void atomicEmailSwapRollback_preservesOriginalUserEmailTokenVersionAndReservation() throws Exception {
        User[] holder = new User[2];
        transactionTemplate.executeWithoutResult(status -> {
            User ga = new User();
            ga.setFullName("Swap GA");
            ga.setEmail("swap.ga@test.com");
            ga.setPassword(passwordEncoder.encode(PASSWORD));
            ga.setRole(User.Role.GLOBAL_ADMIN);
            ga.setAccountStatus(User.AccountStatus.ACTIVE);
            ga = userRepository.save(ga);
            emailReservationService.claimForUser("swap.ga@test.com", ga.getId(), EmailReservation.Status.ACTIVE_USER);

            College col = new College();
            col.setName("Swap College");
            col.setCode("SWAP-1");
            col.setOfficialEmail("swap@col.edu");
            col.setStatus(College.Status.ACTIVE);
            col.setApprovedBy(ga);
            col.setApprovedAt(Instant.now());
            col = collegeRepository.save(col);

            User student = new User();
            student.setCollege(col);
            student.setFullName("Swap Student");
            student.setEmail("orig.student@col.edu");
            student.setPassword(passwordEncoder.encode(PASSWORD));
            student.setRole(User.Role.STUDENT);
            student.setAccountStatus(User.AccountStatus.ACTIVE);
            student = userRepository.save(student);
            emailReservationService.claimForUser("orig.student@col.edu", student.getId(), EmailReservation.Status.ACTIVE_USER);

            holder[0] = ga;
            holder[1] = student;
        });

        String token = obtainToken("orig.student@col.edu");
        Long studentId = holder[1].getId();

        // Attempt to swap to occupied email swap.ga@test.com -> must fail 409 and roll back completely
        mockMvc.perform(put("/api/users/me")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"swap.ga@test.com\"}"))
            .andExpect(status().isConflict());

        User reloaded = userRepository.findById(studentId).orElseThrow();
        assertEquals("orig.student@col.edu", reloaded.getEmail());
        assertEquals(0, reloaded.currentTokenVersion());

        EmailReservation origClaim = reservationRepository.findByEmail("orig.student@col.edu").orElseThrow();
        assertEquals(studentId, origClaim.getOwnerId());
        assertEquals(EmailReservation.OwnerType.USER, origClaim.getOwnerType());
    }

    private String obtainToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        MvcResult result = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
            .andExpect(status().isOk())
            .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("token").asText();
    }
}
