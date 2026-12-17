package com.virtualLaboratory.config;

import com.virtualLaboratory.entities.EmailReservation;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private EmailReservationService emailReservationService;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void createsFirstGlobalAdminWithNullCollegeAndClaimsReservation() {
        when(userRepository.findByRole(User.Role.GLOBAL_ADMIN)).thenReturn(List.of());
        when(userRepository.findWithCollegeByEmailIgnoreCase("root@vls.edu")).thenReturn(Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, emailReservationService, passwordEncoder, "Root Admin", "Root@VLS.edu ", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(User.Role.GLOBAL_ADMIN, saved.getRole());
        assertNull(saved.getCollege());
        assertEquals("root@vls.edu", saved.getEmail());
        assertEquals("Root Admin", saved.getFullName());
        assertEquals(User.AccountStatus.ACTIVE, saved.getAccountStatus());
        assertTrue(passwordEncoder.matches("StrongPass123", saved.getPassword()));

        verify(emailReservationService).claimForUser("root@vls.edu", 1L, EmailReservation.Status.ACTIVE_USER);
    }

    @Test
    void idempotentlyVerifiesReservationWhenGlobalAdminAlreadyExists() {
        User existing = new User();
        existing.setId(10L);
        existing.setEmail("root@vls.edu");
        existing.setRole(User.Role.GLOBAL_ADMIN);
        existing.setAccountStatus(User.AccountStatus.ACTIVE);
        when(userRepository.findByRole(User.Role.GLOBAL_ADMIN)).thenReturn(List.of(existing));

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, emailReservationService, passwordEncoder, "Root Admin", "root@vls.edu", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
        verify(emailReservationService).ensureUserReservationIdempotent(
            "root@vls.edu", 10L, EmailReservation.Status.ACTIVE_USER
        );
    }

    @Test
    void doesNothingWhenBootstrapVariablesAreMissing() {
        when(userRepository.findByRole(User.Role.GLOBAL_ADMIN)).thenReturn(List.of());

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, emailReservationService, passwordEncoder, "Root Admin", "", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
        verify(emailReservationService, never()).claimForUser(any(), any(), any());
    }

    @Test
    void doesNothingWhenEmailAlreadyBelongsToExistingUser() {
        when(userRepository.findByRole(User.Role.GLOBAL_ADMIN)).thenReturn(List.of());
        User existingStudent = new User();
        existingStudent.setRole(User.Role.STUDENT);
        when(userRepository.findWithCollegeByEmailIgnoreCase("student@vls.edu"))
            .thenReturn(Optional.of(existingStudent));

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, emailReservationService, passwordEncoder, "Fake Admin", "student@vls.edu", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
        verify(emailReservationService, never()).claimForUser(any(), any(), any());
    }
}
