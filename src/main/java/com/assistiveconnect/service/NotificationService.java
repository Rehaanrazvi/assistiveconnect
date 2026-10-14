package com.assistiveconnect.service;

import com.assistiveconnect.dto.NotificationResponse;
import com.assistiveconnect.entity.Notification;
import com.assistiveconnect.entity.NotificationType;
import com.assistiveconnect.entity.User;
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

    public void send(User owner, NotificationType type, String recipient, String message) {
        Notification notification = Notification.builder()
                .user(owner)
                .type(type)
                .recipient(recipient)
                .message(message)
                .build();
        notificationRepository.save(notification);

        // STUB: replace this log line with a real SMS/email call later
        log.info("NOTIFICATION [{}] to {}: {}", type, recipient, message);
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> getMyNotifications(User currentUser) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(currentUser.getId())
                .stream().map(NotificationResponse::new).toList();
    }
}