package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.section.SectionCreateRequest;
import com.virtualLaboratory.dto.section.SectionDTO;
import com.virtualLaboratory.dto.section.SectionUpdateRequest;
import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.services.SectionService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/sections")
public class SectionController {
    private final SectionService sectionService;

    public SectionController(SectionService sectionService) {
        this.sectionService = sectionService;
    }

    /**
     * DEAN sees all sections in their college.
     * TEACHER sees only their own sections in their college.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('DEAN','TEACHER')")
    public ResponseEntity<Page<SectionDTO>> getAllSections(
        @RequestParam(required = false) Long batchId,
        @RequestParam(required = false) Long teacherId,
        Pageable pageable
    ) {
        return ResponseEntity.ok(sectionService.getAll(batchId, teacherId, pageable));
    }

    /** Stage 4 Coordinator boundary: returns 403 for all Stage 2 users. */
    @PostMapping
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<SectionDTO> createSection(@Valid @RequestBody SectionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(sectionService.create(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEAN','TEACHER')")
    public ResponseEntity<SectionDTO> getSection(@PathVariable Long id) {
        return ResponseEntity.ok(sectionService.getById(id));
    }

    /** Stage 4 Coordinator boundary: returns 403 for all Stage 2 users. */
    @PutMapping("/{id}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<SectionDTO> updateSection(@PathVariable Long id, @Valid @RequestBody SectionUpdateRequest request) {
        return ResponseEntity.ok(sectionService.update(id, request));
    }

    /** Stage 4 Coordinator boundary: returns 403 for all Stage 2 users. */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Void> deleteSection(@PathVariable Long id) {
        sectionService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/students")
    @PreAuthorize("hasAnyRole('DEAN','TEACHER')")
    public ResponseEntity<List<UserDTO>> getSectionStudents(@PathVariable Long id) {
        return ResponseEntity.ok(sectionService.getStudents(id));
    }

    /** Stage 4 Coordinator boundary: returns 403 for all Stage 2 users. */
    @PostMapping("/{id}/students/{studentId}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Void> enrollStudent(@PathVariable Long id, @PathVariable Long studentId) {
        sectionService.enrollStudent(id, studentId);
        return ResponseEntity.noContent().build();
    }

    /** Stage 4 Coordinator boundary: returns 403 for all Stage 2 users. */
    @DeleteMapping("/{id}/students/{studentId}")
    @PreAuthorize("hasRole('COORDINATOR')")
    public ResponseEntity<Void> unenrollStudent(@PathVariable Long id, @PathVariable Long studentId) {
        sectionService.unenrollStudent(id, studentId);
        return ResponseEntity.noContent().build();
    }
}
