package com.virtualLaboratory.notifications;

public record NotificationEvent(
    Long collegeId,
    Long recipientUserId,
    String eventType,
    String title,
    String message,
    String actionUrl,
    String idempotencyKey
) {
    public static final String COLLEGE_APPROVED = "COLLEGE_APPROVED";
    public static final String USER_REGISTRATION_SUBMITTED = "USER_REGISTRATION_SUBMITTED";
    public static final String USER_REGISTRATION_APPROVED = "USER_REGISTRATION_APPROVED";
    public static final String USER_REGISTRATION_REJECTED = "USER_REGISTRATION_REJECTED";
    public static final String COORDINATOR_APPOINTED = "COORDINATOR_APPOINTED";
    public static final String COORDINATOR_REVOKED = "COORDINATOR_REVOKED";
}
