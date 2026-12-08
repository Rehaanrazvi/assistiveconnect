package com.assistiveconnect.service;

import com.assistiveconnect.dto.NotificationResponse;
import com.assistiveconnect.entity.Notification;
import com.assistiveconnect.entity.NotificationType;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.notification.NotificationSender;
import com.assistiveconnect.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final NotificationSender sender;

    public void send(User owner, NotificationType type, String phone, String email, String message) {
        Notification notification = Notification.builder()
                .user(owner)
                .type(type)
                .recipient(phone)
                .message(message)
                .build();
        notificationRepository.save(notification);

        String subject = (type == NotificationType.SOS_ALERT)
                ? "EMERGENCY ALERT: " + owner.getName() + " needs help"
                : "AssistiveConnect update";

        // Never let a sending problem break the caller (for example the SOS itself)
        try {
            sender.send(phone, email, subject, message);
        } catch (Exception e) {
            log.error("Failed to send notification to phone={} email={}: {}", phone, email, e.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(User currentUser) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream().map(NotificationResponse::new).toList();
    }
}