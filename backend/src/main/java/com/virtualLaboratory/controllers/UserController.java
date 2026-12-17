package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.user.PasswordChangeRequest;
import com.virtualLaboratory.dto.user.PasswordResetRequest;
import com.virtualLaboratory.dto.user.SelfProfileUpdateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.dto.user.UserUpdateRequest;
import com.virtualLaboratory.services.UserService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/users")
@Validated
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Disabled during Stage 2 until Stage 3 implements approved-college Student/Teacher signup.
     */
    @PostMapping({ "", "/" })
    public ResponseEntity<Void> createUserDisabled() {
        throw new ResponseStatusException(
            HttpStatus.FORBIDDEN,
            "Public Student and Teacher registration opens in Stage 3 after college onboarding"
        );
    }

    /** DEAN-only: list users belonging to the authenticated Dean's college. */
    @GetMapping({ "", "/" })
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<Page<UserDTO>> getAllUsers(
        @RequestParam(required = false) String role,
        @RequestParam(required = false) Long batchId,
        Pageable pageable
    ) {
        return ResponseEntity.ok(userService.getUsers(role, batchId, pageable));
    }

    /**
     * DEAN can retrieve users in their own college.
     * Any other authenticated user may only retrieve their own profile.
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /** DEAN-only: update TEACHER/STUDENT name or email within own college. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<UserDTO> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(id, request));
    }

    /** DEAN-only: toggle ACTIVE/INACTIVE status for TEACHER/STUDENT within own college. */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<UserDTO> updateUserStatus(@PathVariable Long id, @Valid @RequestBody UserStatusUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUserStatus(id, request));
    }

    /** Any authenticated user: update own name and email. */
    @PutMapping("/me")
    public ResponseEntity<UserDTO> updateMyProfile(@Valid @RequestBody SelfProfileUpdateRequest request) {
        return ResponseEntity.ok(userService.updateMyProfile(request));
    }

    /** DEAN-only: delete zero-history TEACHER/STUDENT within own college. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    /** DEAN-only: reset password for TEACHER/STUDENT within own college. */
    @PutMapping("/{id}/password")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        userService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    /** Any authenticated user: change own password. */
    @PutMapping("/me/password")
    public ResponseEntity<Void> changeMyPassword(@Valid @RequestBody PasswordChangeRequest request) {
        userService.changeMyPassword(request);
        return ResponseEntity.noContent().build();
    }
}
