package com.virtualLaboratory.controllers;

import com.virtualLaboratory.dto.notification.NotificationDTO;
import com.virtualLaboratory.dto.notification.NotificationFeedDTO;
import com.virtualLaboratory.services.JpaInAppNotificationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {
    private final JpaInAppNotificationService notificationService;

    public NotificationController(JpaInAppNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping({ "", "/" })
    public ResponseEntity<NotificationFeedDTO> listMyNotifications(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(notificationService.listMyNotifications(page, size));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<NotificationDTO> markRead(@PathVariable Long id) {
        return ResponseEntity.ok(notificationService.markRead(id));
    }

    @PutMapping("/read-all")
    public ResponseEntity<Map<String, Long>> markAllRead() {
        long unreadCount = notificationService.markAllRead();
        return ResponseEntity.ok(Map.of("unreadCount", unreadCount));
    }
}
