package com.virtualLaboratory.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.EmailReservationRepository;
import com.virtualLaboratory.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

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

/**
 * Verifies that concurrent requests cannot deactivate the last remaining active GLOBAL_ADMIN account.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LastAdminConcurrencyTest {

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired UserRepository userRepository;
    @Autowired EmailReservationRepository emailReservationRepository;
    @Autowired PasswordEncoder passwordEncoder;

    private static final String PASSWORD = "Password123";

    @AfterEach
    void tearDown() {
        emailReservationRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void concurrentDeactivationOfLastTwoGlobalAdmins_leavesAtLeastOneActiveGlobalAdmin() throws Exception {
        User admin1 = saveGlobalAdmin("conc.admin1@test.com", "Global Admin One");
        User admin2 = saveGlobalAdmin("conc.admin2@test.com", "Global Admin Two");

        String token1 = obtainToken("conc.admin1@test.com");
        String token2 = obtainToken("conc.admin2@test.com");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Future<Integer> status1 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/admin/global-admins/" + admin2.getId() + "/status")
                    .header("Authorization", "Bearer " + token1)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"active\":false}"))
                .andReturn().getResponse().getStatus();
        });

        Future<Integer> status2 = pool.submit(() -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/admin/global-admins/" + admin1.getId() + "/status")
                    .header("Authorization", "Bearer " + token2)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"active\":false}"))
                .andReturn().getResponse().getStatus();
        });

        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        int s1 = status1.get(15, TimeUnit.SECONDS);
        int s2 = status2.get(15, TimeUnit.SECONDS);
        pool.shutdown();

        List<Integer> outcomes = List.of(s1, s2);
        assertEquals(1, outcomes.stream().filter(s -> s == 200).count(),
            "Exactly one concurrent deactivation should succeed, got statuses: " + outcomes);
        assertEquals(1, outcomes.stream().filter(s -> s == 409).count(),
            "The second concurrent deactivation should fail with 409 Conflict, got statuses: " + outcomes);
        assertEquals(1, userRepository.countByRoleAndAccountStatus(
            User.Role.GLOBAL_ADMIN, User.AccountStatus.ACTIVE));
    }

    private User saveGlobalAdmin(String email, String name) {
        User u = new User();
        u.setCollege(null);
        u.setEmail(email);
        u.setFullName(name);
        u.setPassword(passwordEncoder.encode(PASSWORD));
        u.setRole(User.Role.GLOBAL_ADMIN);
        u.setAccountStatus(User.AccountStatus.ACTIVE);
        u.setTokenVersion(0);
        return userRepository.save(u);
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
