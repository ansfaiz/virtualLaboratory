package com.virtualLaboratory.dto.notification;

import java.util.List;

public record NotificationFeedDTO(
    List<NotificationDTO> items,
    long unreadCount,
    long totalElements
) {
}
