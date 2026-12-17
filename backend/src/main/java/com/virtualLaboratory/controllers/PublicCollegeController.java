package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.college.ApprovedCollegeDTO;
import com.virtualLaboratory.dto.college.CollegeRegisterRequest;
import com.virtualLaboratory.dto.college.CollegeRegistrationResponse;
import com.virtualLaboratory.services.CollegeQueryService;
import com.virtualLaboratory.services.CollegeRegistrationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/colleges")
public class PublicCollegeController {
    private final CollegeRegistrationService collegeRegistrationService;
    private final CollegeQueryService collegeQueryService;

    public PublicCollegeController(CollegeRegistrationService collegeRegistrationService,
                                   CollegeQueryService collegeQueryService) {
        this.collegeRegistrationService = collegeRegistrationService;
        this.collegeQueryService = collegeQueryService;
    }

    @PostMapping({ "/register", "/register/" })
    public ResponseEntity<CollegeRegistrationResponse> registerCollege(
            @Valid @RequestBody CollegeRegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(collegeRegistrationService.register(request));
    }

    @GetMapping({ "/approved", "/approved/" })
    public ResponseEntity<Page<ApprovedCollegeDTO>> getApprovedColleges(
            @RequestParam(required = false) String q,
            Pageable pageable) {
        return ResponseEntity.ok(collegeQueryService.getApprovedColleges(q, pageable));
    }
}
