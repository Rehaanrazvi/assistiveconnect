package com.assistiveconnect.service;

import com.assistiveconnect.dto.NotificationResponse;
import com.assistiveconnect.entity.DeliveryStatus;
import com.assistiveconnect.entity.Notification;
import com.assistiveconnect.entity.NotificationType;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.notification.NotificationCreatedEvent;
import com.assistiveconnect.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final ApplicationEventPublisher eventPublisher;

    public void send(User owner, NotificationType type, String phone, String email, String message) {
        Notification notification = Notification.builder()
                .user(owner)
                .type(type)
                .recipient(phone)
                .message(message)
                .status(DeliveryStatus.PENDING)
                .build();
        Notification saved = notificationRepository.save(notification);

        String subject = (type == NotificationType.SOS_ALERT)
                ? "EMERGENCY ALERT: " + owner.getName() + " needs help"
                : "AssistiveConnect update";

        // The dispatcher picks this up after the transaction commits and sends in the background
        eventPublisher.publishEvent(new NotificationCreatedEvent(saved.getId(), phone, email, subject, message));
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(User currentUser) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream().map(NotificationResponse::new).toList();
    }
}