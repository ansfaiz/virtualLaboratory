package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.department.DepartmentCreateRequest;
import com.virtualLaboratory.dto.department.DepartmentDTO;
import com.virtualLaboratory.dto.department.DepartmentStatusUpdateRequest;
import com.virtualLaboratory.dto.department.DepartmentUpdateRequest;
import com.virtualLaboratory.services.DepartmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dean/departments")
@PreAuthorize("hasRole('DEAN')")
public class DeanDepartmentController {
    private final DepartmentService departmentService;

    public DeanDepartmentController(DepartmentService departmentService) {
        this.departmentService = departmentService;
    }

    @GetMapping({ "", "/" })
    public ResponseEntity<List<DepartmentDTO>> getDepartments() {
        return ResponseEntity.ok(departmentService.getCollegeDepartments());
    }

    @PostMapping({ "", "/" })
    public ResponseEntity<DepartmentDTO> createDepartment(@Valid @RequestBody DepartmentCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(departmentService.create(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<DepartmentDTO> updateDepartment(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentUpdateRequest request) {
        return ResponseEntity.ok(departmentService.update(id, request));
    }

    @PutMapping("/{id}/status")
    public ResponseEntity<DepartmentDTO> updateDepartmentStatus(
            @PathVariable Long id,
            @Valid @RequestBody DepartmentStatusUpdateRequest request) {
        return ResponseEntity.ok(departmentService.updateStatus(id, request.active()));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteDepartment(@PathVariable Long id) {
        departmentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
