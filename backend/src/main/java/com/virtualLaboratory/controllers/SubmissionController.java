package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.submission.SubmissionCreateRequest;
import com.virtualLaboratory.dto.submission.SubmissionDTO;
import com.virtualLaboratory.dto.submission.SubmissionGradeRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunRequest;
import com.virtualLaboratory.dto.submission.SubmissionRunResponse;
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
@RequestMapping("/api/submissions")
public class SubmissionController {
    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    /**
     * ADMIN/TEACHER: list submissions for their own assignments.
     * Service enforces TEACHER sees only their own assignments' submissions.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<Page<SubmissionDTO>> getSubmissions(
        @RequestParam(required = false) Long assignmentId,
        @RequestParam(required = false) String status,
        @RequestParam(required = false) Long sectionId,
        Pageable pageable
    ) {
        return ResponseEntity.ok(submissionService.getSubmissions(assignmentId, status, sectionId, pageable));
    }

    /** STUDENT only — submit their own work. */
    @PostMapping
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<SubmissionDTO> createSubmission(@Valid @RequestBody SubmissionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(submissionService.createSubmission(request));
    }

    /**
     * Executes student code via the configured provider-independent execution layer.
     * STUDENT only — does not create an official Submission record.
     */
    @PostMapping("/run")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<SubmissionRunResponse> runSubmission(@Valid @RequestBody SubmissionRunRequest request) {
        return ResponseEntity.ok(submissionService.run(request));
    }

    /**
     * ADMIN: any submission.
     * TEACHER: any submission for their assignments (service enforces ownership).
     * STUDENT: their own submission only (service enforces ownership).
     */
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER','STUDENT')")
    public ResponseEntity<SubmissionDTO> getSubmission(@PathVariable Long id) {
        return ResponseEntity.ok(submissionService.getSubmission(id));
    }

    /**
     * ADMIN/TEACHER only.
     * Service enforces: TEACHER may only grade submissions for their own assignments.
     */
    @PutMapping("/{id}/grade")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<SubmissionDTO> gradeSubmission(@PathVariable Long id, @Valid @RequestBody SubmissionGradeRequest request) {
        return ResponseEntity.ok(submissionService.grade(id, request));
    }

    /** STUDENT only — returns all of their own submissions. */
    @GetMapping("/my")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<List<SubmissionDTO>> getMySubmissions() {
        return ResponseEntity.ok(submissionService.getMySubmissions());
    }
}
