package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.assignment.AssignmentCreateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentDTO;
import com.virtualLaboratory.dto.assignment.AssignmentUpdateRequest;
import com.virtualLaboratory.dto.assignment.AssignmentWithStatusDTO;
import com.virtualLaboratory.dto.submission.SubmissionDTO;
import com.virtualLaboratory.services.AssignmentService;
import com.virtualLaboratory.services.SubmissionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/assignments")
public class AssignmentController {
    private final AssignmentService assignmentService;
    private final SubmissionService submissionService;

    public AssignmentController(AssignmentService assignmentService, SubmissionService submissionService) {
        this.assignmentService = assignmentService;
        this.submissionService = submissionService;
    }

    /**
     * TEACHER: returns only their own assignments.
     * ADMIN: returns all assignments (handled inside AssignmentService.getTeacherAssignments).
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<Page<AssignmentDTO>> getAssignments(
        @RequestParam(required = false) String status,
        @RequestParam(required = false) Long sectionId,
        Pageable pageable
    ) {
        return ResponseEntity.ok(assignmentService.getTeacherAssignments(status, sectionId, pageable));
    }

    @PostMapping
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<AssignmentDTO> createAssignment(@Valid @RequestBody AssignmentCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assignmentService.create(request));
    }

    /**
     * ADMIN/TEACHER: any assignment (service enforces ownership for TEACHER).
     * STUDENT: only published assignments in their section (service enforces this).
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")
    public ResponseEntity<AssignmentDTO> getAssignment(@PathVariable Long id) {
        return ResponseEntity.ok(assignmentService.getById(id));
    }

    /** Service enforces: TEACHER may only update their own assignments. ADMIN may update any. */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<AssignmentDTO> updateAssignment(@PathVariable Long id, @Valid @RequestBody AssignmentUpdateRequest request) {
        return ResponseEntity.ok(assignmentService.update(id, request));
    }

    /** Service enforces: TEACHER may only delete their own assignments. ADMIN may delete any. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<Void> deleteAssignment(@PathVariable Long id) {
        assignmentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** Service enforces: TEACHER may only publish their own assignments. ADMIN may publish any. */
    @PutMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<AssignmentDTO> publishAssignment(@PathVariable Long id) {
        return ResponseEntity.ok(assignmentService.publish(id));
    }

    /** STUDENT only — returns published assignments for the student's own section. */
    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<AssignmentWithStatusDTO>> getStudentAssignments() {
        return ResponseEntity.ok(assignmentService.getStudentAssignments());
    }

    /** Service enforces ownership for TEACHER. ADMIN may assign any section to any assignment. */
    @PostMapping("/{id}/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<Void> assignSection(@PathVariable Long id, @PathVariable Long sectionId) {
        assignmentService.assignSection(id, sectionId);
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<Void> unassignSection(@PathVariable Long id, @PathVariable Long sectionId) {
        assignmentService.unassignSection(id, sectionId);
        return ResponseEntity.noContent().build();
    }

    /**
     * ADMIN/TEACHER can list all submissions for an assignment (service enforces ownership for TEACHER).
     * STUDENT gets only their own submission.
     */
    @GetMapping("/{id}/submissions")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")
    public ResponseEntity<List<SubmissionDTO>> getAssignmentSubmissions(@PathVariable Long id) {
        return ResponseEntity.ok(submissionService.getAssignmentSubmissions(id));
    }
}
