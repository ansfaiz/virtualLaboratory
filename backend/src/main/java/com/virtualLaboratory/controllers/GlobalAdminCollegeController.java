package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.college.CollegeDTO;
import com.virtualLaboratory.dto.college.CollegeRegistrationRequestDTO;
import com.virtualLaboratory.dto.college.CollegeRejectRequest;
import com.virtualLaboratory.dto.college.CollegeSuspendRequest;
import com.virtualLaboratory.dto.college.DeanAppointmentDTO;
import com.virtualLaboratory.dto.college.DeanTransferRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.dto.user.UserStatusUpdateRequest;
import com.virtualLaboratory.services.GlobalAdminCollegeService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('GLOBAL_ADMIN')")
public class GlobalAdminCollegeController {
    private final GlobalAdminCollegeService globalAdminCollegeService;

    public GlobalAdminCollegeController(GlobalAdminCollegeService globalAdminCollegeService) {
        this.globalAdminCollegeService = globalAdminCollegeService;
    }

    @GetMapping("/college-requests")
    public ResponseEntity<Page<CollegeRegistrationRequestDTO>> listCollegeRequests(
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return ResponseEntity.ok(globalAdminCollegeService.listRequests(status, pageable));
    }

    @GetMapping("/college-requests/{id}")
    public ResponseEntity<CollegeRegistrationRequestDTO> getCollegeRequest(@PathVariable Long id) {
        return ResponseEntity.ok(globalAdminCollegeService.getRequest(id));
    }

    @PutMapping("/college-requests/{id}/approve")
    public ResponseEntity<CollegeDTO> approveCollegeRequest(@PathVariable Long id) {
        return ResponseEntity.ok(globalAdminCollegeService.approveRequest(id));
    }

    @PutMapping("/college-requests/{id}/reject")
    public ResponseEntity<CollegeRegistrationRequestDTO> rejectCollegeRequest(
            @PathVariable Long id,
            @Valid @RequestBody CollegeRejectRequest request) {
        return ResponseEntity.ok(globalAdminCollegeService.rejectRequest(id, request));
    }

    @GetMapping("/colleges")
    public ResponseEntity<Page<CollegeDTO>> listColleges(
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return ResponseEntity.ok(globalAdminCollegeService.listColleges(status, pageable));
    }

    @GetMapping("/colleges/{id}")
    public ResponseEntity<CollegeDTO> getCollege(@PathVariable Long id) {
        return ResponseEntity.ok(globalAdminCollegeService.getCollege(id));
    }

    @PutMapping("/colleges/{id}/suspend")
    public ResponseEntity<CollegeDTO> suspendCollege(
            @PathVariable Long id,
            @Valid @RequestBody CollegeSuspendRequest request) {
        return ResponseEntity.ok(globalAdminCollegeService.suspendCollege(id, request));
    }

    @PutMapping("/colleges/{id}/activate")
    public ResponseEntity<CollegeDTO> activateCollege(@PathVariable Long id) {
        return ResponseEntity.ok(globalAdminCollegeService.activateCollege(id));
    }

    @GetMapping("/colleges/{id}/dean-appointments")
    public ResponseEntity<List<DeanAppointmentDTO>> listDeanAppointments(@PathVariable Long id) {
        return ResponseEntity.ok(globalAdminCollegeService.listDeanAppointments(id));
    }

    @PutMapping("/colleges/{id}/dean/transfer")
    public ResponseEntity<DeanAppointmentDTO> appointOrTransferDean(
            @PathVariable Long id,
            @Valid @RequestBody DeanTransferRequest request) {
        return ResponseEntity.ok(globalAdminCollegeService.appointOrTransferDean(id, request));
    }

    @PutMapping("/colleges/{id}/dean/revoke")
    public ResponseEntity<Void> revokeActiveDean(@PathVariable Long id) {
        globalAdminCollegeService.revokeActiveDean(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/deans/{userId}/status")
    public ResponseEntity<UserDTO> updateDeanStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UserStatusUpdateRequest request) {
        return ResponseEntity.ok(globalAdminCollegeService.updateDeanStatus(userId, request));
    }

    @GetMapping("/global-admins")
    public ResponseEntity<List<UserDTO>> listGlobalAdmins() {
        return ResponseEntity.ok(globalAdminCollegeService.listGlobalAdmins());
    }

    @PutMapping("/global-admins/{userId}/status")
    public ResponseEntity<UserDTO> updateGlobalAdminStatus(
            @PathVariable Long userId,
            @Valid @RequestBody UserStatusUpdateRequest request) {
        return ResponseEntity.ok(globalAdminCollegeService.updateGlobalAdminStatus(userId, request));
    }
}
