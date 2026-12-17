package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.batch.BatchCreateRequest;
import com.virtualLaboratory.dto.batch.BatchDTO;
import com.virtualLaboratory.dto.batch.BatchUpdateRequest;
import com.virtualLaboratory.services.BatchService;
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
@RequestMapping("/api/batches")
public class BatchController {
    private final BatchService batchService;

    public BatchController(BatchService batchService) {
        this.batchService = batchService;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEAN','TEACHER','STUDENT')")
    public ResponseEntity<List<BatchDTO>> getAllBatches() {
        return ResponseEntity.ok(batchService.getAll());
    }

    @PostMapping
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<BatchDTO> createBatch(@Valid @RequestBody BatchCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(batchService.create(request));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('DEAN','TEACHER','STUDENT')")
    public ResponseEntity<BatchDTO> getBatch(@PathVariable Long id) {
        return ResponseEntity.ok(batchService.getById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<BatchDTO> updateBatch(@PathVariable Long id, @Valid @RequestBody BatchUpdateRequest request) {
        return ResponseEntity.ok(batchService.update(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<Void> deleteBatch(@PathVariable Long id) {
        batchService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
