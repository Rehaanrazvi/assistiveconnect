package com.assistiveconnect.notification;

public record NotificationCreatedEvent(Long notificationId, String phone, String email,
                                       String subject, String body) {
}