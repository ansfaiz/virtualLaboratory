package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.analytics.AdminAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.SectionAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.StudentAnalyticsDTO;
import com.virtualLaboratory.dto.analytics.TeacherAnalyticsDTO;
import com.virtualLaboratory.services.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminAnalyticsDTO> getAdminAnalytics() {
        return ResponseEntity.ok(analyticsService.getAdminAnalytics());
    }

    /**
     * TEACHER only: returns analytics for the authenticated teacher's assignments/submissions.
     */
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

    /**
     * ADMIN: any section.
     * TEACHER: only sections they own (enforced inside AnalyticsService).
     */
    @GetMapping("/sections/{sectionId}")
    @PreAuthorize("hasAnyRole('ADMIN','TEACHER')")
    public ResponseEntity<SectionAnalyticsDTO> getSectionAnalytics(@PathVariable Long sectionId) {
        return ResponseEntity.ok(analyticsService.getSectionAnalytics(sectionId));
    }
}
