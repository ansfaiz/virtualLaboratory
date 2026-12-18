package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.dean.ApproveRegistrationRequest;
import com.virtualLaboratory.dto.dean.RejectRegistrationRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.services.DeanRegistrationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dean/registrations")
@PreAuthorize("hasRole('DEAN')")
public class DeanRegistrationController {
    private final DeanRegistrationService deanRegistrationService;

    public DeanRegistrationController(DeanRegistrationService deanRegistrationService) {
        this.deanRegistrationService = deanRegistrationService;
    }

    @GetMapping({ "", "/" })
    public ResponseEntity<Page<UserDTO>> listRegistrations(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String q,
            Pageable pageable) {
        return ResponseEntity.ok(
            deanRegistrationService.listRegistrations(status, role, departmentId, q, pageable));
    }

    @PutMapping("/{userId}/approve")
    public ResponseEntity<UserDTO> approveRegistration(
            @PathVariable Long userId,
            @RequestBody(required = false) @Valid ApproveRegistrationRequest request) {
        return ResponseEntity.ok(deanRegistrationService.approveRegistration(userId, request));
    }

    @PutMapping("/{userId}/reject")
    public ResponseEntity<UserDTO> rejectRegistration(
            @PathVariable Long userId,
            @Valid @RequestBody RejectRegistrationRequest request) {
        return ResponseEntity.ok(deanRegistrationService.rejectRegistration(userId, request));
    }

    @DeleteMapping("/{userId}")
    public ResponseEntity<Void> purgeRejectedStub(@PathVariable Long userId) {
        deanRegistrationService.purgeRejectedStub(userId);
        return ResponseEntity.noContent().build();
    }
}
