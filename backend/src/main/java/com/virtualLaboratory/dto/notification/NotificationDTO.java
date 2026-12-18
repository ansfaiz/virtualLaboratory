package com.virtualLaboratory.dto.notification;

import java.time.Instant;

public record NotificationDTO(
    Long id,
    Long collegeId,
    String eventType,
    String title,
    String message,
    String actionUrl,
    boolean read,
    Instant readAt,
    Instant createdAt
) {
}
