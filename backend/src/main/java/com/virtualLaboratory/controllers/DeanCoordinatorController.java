package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.dean.CoordinatorAppointRequest;
import com.virtualLaboratory.dto.dean.CoordinatorAppointmentDTO;
import com.virtualLaboratory.dto.dean.CoordinatorReassignRequest;
import com.virtualLaboratory.dto.dean.CoordinatorRevokeRequest;
import com.virtualLaboratory.services.DeanCoordinatorService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dean/coordinators")
@PreAuthorize("hasRole('DEAN')")
public class DeanCoordinatorController {
    private final DeanCoordinatorService deanCoordinatorService;

    public DeanCoordinatorController(DeanCoordinatorService deanCoordinatorService) {
        this.deanCoordinatorService = deanCoordinatorService;
    }

    @GetMapping({ "", "/" })
    public ResponseEntity<List<CoordinatorAppointmentDTO>> listAppointments() {
        return ResponseEntity.ok(deanCoordinatorService.listAppointments());
    }

    @PostMapping("/appoint")
    public ResponseEntity<CoordinatorAppointmentDTO> appointCoordinator(
            @Valid @RequestBody CoordinatorAppointRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(deanCoordinatorService.appoint(request));
    }

    @PutMapping("/{id}/revoke")
    public ResponseEntity<CoordinatorAppointmentDTO> revokeCoordinator(
            @PathVariable Long id,
            @RequestBody(required = false) @Valid CoordinatorRevokeRequest request) {
        return ResponseEntity.ok(deanCoordinatorService.revoke(id, request));
    }

    @PutMapping("/batches/{batchId}/reassign")
    public ResponseEntity<CoordinatorAppointmentDTO> reassignBatchCoordinator(
            @PathVariable Long batchId,
            @Valid @RequestBody CoordinatorReassignRequest request) {
        return ResponseEntity.ok(deanCoordinatorService.reassignBatchCoordinator(batchId, request));
    }
}
