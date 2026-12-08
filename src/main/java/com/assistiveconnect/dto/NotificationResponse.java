package com.assistiveconnect.dto;

import com.assistiveconnect.entity.DeliveryStatus;
import com.assistiveconnect.entity.Notification;
import com.assistiveconnect.entity.NotificationType;
import lombok.Getter;

import java.time.Instant;

@Getter
public class NotificationResponse {
    private final Long id;
    private final NotificationType type;
    private final String recipient;
    private final String message;
    private final Instant createdAt;
    private final DeliveryStatus status;
    private final String error;


    public NotificationResponse(Notification n) {
        this.id = n.getId();
        this.type = n.getType();
        this.recipient = n.getRecipient();
        this.message = n.getMessage();
        this.createdAt = n.getCreatedAt();
        this.status = n.getStatus();
        this.error = n.getError();
    }
}