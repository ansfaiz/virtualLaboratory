package com.virtualLaboratory.notifications;

/**
 * Minimal Stage 3 notification integration boundary (DEC-15 Option A).
 * Stage 8 swaps the backing implementation to an Outbox/Kafka event publisher.
 */
public interface NotificationPort {
    void publish(NotificationEvent event);
}
