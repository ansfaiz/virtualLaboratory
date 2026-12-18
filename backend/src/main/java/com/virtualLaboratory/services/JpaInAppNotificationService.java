package com.virtualLaboratory.services;

import com.virtualLaboratory.dto.notification.NotificationDTO;
import com.virtualLaboratory.dto.notification.NotificationFeedDTO;
import com.virtualLaboratory.entities.Notification;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.exception.ResourceNotFoundException;
import com.virtualLaboratory.notifications.NotificationEvent;
import com.virtualLaboratory.notifications.NotificationPort;
import com.virtualLaboratory.repository.NotificationRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class JpaInAppNotificationService implements NotificationPort {
    private final NotificationRepository notificationRepository;
    private final CurrentUserService currentUserService;

    public JpaInAppNotificationService(NotificationRepository notificationRepository,
                                         CurrentUserService currentUserService) {
        this.notificationRepository = notificationRepository;
        this.currentUserService = currentUserService;
    }

    @Override
    @Transactional
    public void publish(NotificationEvent event) {
        if (event == null || event.recipientUserId() == null
            || event.idempotencyKey() == null || event.idempotencyKey().isBlank()) {
            return;
        }
        String key = truncate(event.idempotencyKey().trim(), 160);
        if (notificationRepository.existsByIdempotencyKey(key)) {
            return;
        }

        Notification notification = new Notification();
        notification.setCollegeId(event.collegeId());
        notification.setRecipientUserId(event.recipientUserId());
        notification.setEventType(truncate(nonBlank(event.eventType(), "SYSTEM"), 100));
        notification.setTitle(truncate(nonBlank(event.title(), "Notification"), 200));
        notification.setMessage(truncate(nonBlank(event.message(), ""), 1000));
        notification.setActionUrl(event.actionUrl() != null ? truncate(event.actionUrl().trim(), 255) : null);
        notification.setIdempotencyKey(key);
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public NotificationFeedDTO listMyNotifications(int page, int size) {
        User currentUser = currentUserService.getCurrentUser();
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        Page<Notification> result = notificationRepository
            .findByRecipientUserIdOrderByCreatedAtDescIdDesc(currentUser.getId(), PageRequest.of(safePage, safeSize));
        long unreadCount = notificationRepository.countByRecipientUserIdAndReadAtIsNull(currentUser.getId());
        List<NotificationDTO> items = result.getContent().stream()
            .filter(n -> isVisibleToUser(n, currentUser))
            .map(this::toDto)
            .toList();
        return new NotificationFeedDTO(items, unreadCount, result.getTotalElements());
    }

    @Transactional
    public NotificationDTO markRead(Long notificationId) {
        User currentUser = currentUserService.getCurrentUser();
        Notification notification = notificationRepository
            .findByIdAndRecipientUserId(notificationId, currentUser.getId())
            .filter(n -> isVisibleToUser(n, currentUser))
            .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));

        if (notification.getReadAt() == null) {
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return toDto(notification);
    }

    @Transactional
    public long markAllRead() {
        User currentUser = currentUserService.getCurrentUser();
        notificationRepository.markAllReadByRecipientUserId(currentUser.getId(), Instant.now());
        return 0L;
    }

    private static boolean isVisibleToUser(Notification notification, User user) {
        if (user.getRole() == User.Role.GLOBAL_ADMIN) {
            return true;
        }
        if (user.getCollege() == null || notification.getCollegeId() == null) {
            return true;
        }
        return notification.getCollegeId().equals(user.getCollege().getId());
    }

    private NotificationDTO toDto(Notification n) {
        return new NotificationDTO(
            n.getId(),
            n.getCollegeId(),
            n.getEventType(),
            n.getTitle(),
            n.getMessage(),
            n.getActionUrl(),
            n.getReadAt() != null,
            n.getReadAt(),
            n.getCreatedAt()
        );
    }

    private static String nonBlank(String value, String fallback) {
        return value != null && !value.isBlank() ? value.trim() : fallback;
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen);
    }
}
