package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.analytics.DeanAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.GlobalAdminAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.SectionAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.StudentAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.TeacherAnalyticsDTO;
import com.virtualLaboratory.services.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/global-admin")
    @PreAuthorize("hasRole('GLOBAL_ADMIN')")
    public ResponseEntity<GlobalAdminAnalyticsDTO> getGlobalAdminAnalytics() {
        return ResponseEntity.ok(analyticsService.getGlobalAdminAnalytics());
    }

    @GetMapping("/dean")
    @PreAuthorize("hasRole('DEAN')")
    public ResponseEntity<DeanAnalyticsDTO> getDeanAnalytics() {
        return ResponseEntity.ok(analyticsService.getDeanAnalytics());
    }

    @GetMapping("/teacher")
    @PreAuthorize("hasRole('TEACHER')")
    public ResponseEntity<TeacherAnalyticsDTO> getTeacherAnalytics(@RequestParam(required = false) Long sectionId) {
        return ResponseEntity.ok(analyticsService.getTeacherAnalytics(sectionId));
    }

    @GetMapping("/student")
    @PreAuthorize("hasRole('STUDENT')")
    public ResponseEntity<StudentAnalyticsDTO> getStudentAnalytics() {
        return ResponseEntity.ok(analyticsService.getStudentAnalytics());
    }

    @GetMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('DEAN','TEACHER')")
    public ResponseEntity<SectionAnalyticsDTO> getSectionAnalytics(@PathVariable Long sectionId) {
        return ResponseEntity.ok(analyticsService.getSectionAnalytics(sectionId));
    }
}
