package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.user.AdminUserCreateRequest;
import com.virtualLaboratory.dto.user.PasswordChangeRequest;
import com.virtualLaboratory.dto.user.PasswordResetRequest;
import com.virtualLaboratory.dto.user.SelfProfileUpdateRequest;
import com.virtualLaboratory.dto.user.UserCreateRequest;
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
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
@Validated
public class UserController {
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Public endpoint — always creates a STUDENT regardless of any role field
     * supplied by the caller (enforced in UserService.createUser).
     */
    @PostMapping({ "", "/" })
    public ResponseEntity<UserDTO> createUser(@Valid @RequestBody UserCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUser(request));
    }

    /** ADMIN-only: create ADMIN, TEACHER, or STUDENT user accounts. */
    @PostMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDTO> createUserByAdmin(@Valid @RequestBody AdminUserCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userService.createUserByAdmin(request));
    }

    /** ADMIN-only: list all users with optional role / batchId filter. */
    @GetMapping({ "", "/" })
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UserDTO>> getAllUsers(
        @RequestParam(required = false) String role,
        @RequestParam(required = false) Long batchId,
        Pageable pageable
    ) {
        return ResponseEntity.ok(userService.getUsers(role, batchId, pageable));
    }

    /**
     * ADMIN can retrieve any user.
     * Any other authenticated user may only retrieve their own profile.
     * Ownership check is enforced inside UserService.getUserById.
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserDTO> getUserById(@PathVariable Long id) {
        return ResponseEntity.ok(userService.getUserById(id));
    }

    /** ADMIN-only: update user fields including role. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDTO> updateUser(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUser(id, request));
    }

    /** ADMIN-only: activate or deactivate a user account. */
    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserDTO> updateUserStatus(@PathVariable Long id, @Valid @RequestBody UserStatusUpdateRequest request) {
        return ResponseEntity.ok(userService.updateUserStatus(id, request));
    }

    /** Any authenticated user: update their own name and email. */
    @PutMapping("/me")
    public ResponseEntity<UserDTO> updateMyProfile(@Valid @RequestBody SelfProfileUpdateRequest request) {
        return ResponseEntity.ok(userService.updateMyProfile(request));
    }

    /** ADMIN-only: delete a user. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteUser(@PathVariable Long id) {
        userService.deleteUser(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * ADMIN-only: reset another user's password without knowing the current one.
     * Self-service password change uses PUT /api/users/me/password instead.
     */
    @PutMapping("/{id}/password")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        userService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    /**
     * Any authenticated user may change their own password by supplying their
     * current password first. This prevents an attacker who has seized an
     * active session from changing the password without knowing it.
     */
    @PutMapping("/me/password")
    public ResponseEntity<Void> changeMyPassword(@Valid @RequestBody PasswordChangeRequest request) {
        userService.changeMyPassword(request);
        return ResponseEntity.noContent().build();
    }
}
