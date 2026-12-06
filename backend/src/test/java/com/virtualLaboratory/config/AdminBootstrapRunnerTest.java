package com.virtualLaboratory.config;

import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminBootstrapRunnerTest {

    @Mock
    private UserRepository userRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void createsFirstAdminWhenNoAdminExistsAndEnvVarsPresent() {
        when(userRepository.countByRole(User.Role.ADMIN)).thenReturn(0L);
        when(userRepository.findByEmail("root@vls.edu")).thenReturn(null);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, passwordEncoder, "Root Admin", "root@vls.edu", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals(User.Role.ADMIN, saved.getRole());
        assertEquals("root@vls.edu", saved.getEmail());
        assertEquals("Root Admin", saved.getFullName());
        assertTrue(saved.isActive());
        assertTrue(passwordEncoder.matches("StrongPass123", saved.getPassword()));
    }

    @Test
    void doesNothingWhenAdminAlreadyExists() {
        when(userRepository.countByRole(User.Role.ADMIN)).thenReturn(1L);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, passwordEncoder, "Root Admin", "root@vls.edu", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNothingWhenBootstrapVariablesAreMissing() {
        when(userRepository.countByRole(User.Role.ADMIN)).thenReturn(0L);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, passwordEncoder, "Root Admin", "", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }

    @Test
    void doesNothingWhenEmailAlreadyBelongsToExistingUser() {
        when(userRepository.countByRole(User.Role.ADMIN)).thenReturn(0L);
        User existingStudent = new User();
        existingStudent.setRole(User.Role.STUDENT);
        when(userRepository.findByEmail("student@vls.edu")).thenReturn(existingStudent);

        AdminBootstrapRunner runner = new AdminBootstrapRunner(
            userRepository, passwordEncoder, "Fake Admin", "student@vls.edu", "StrongPass123"
        );
        runner.run(new DefaultApplicationArguments());

        verify(userRepository, never()).save(any());
    }
}
