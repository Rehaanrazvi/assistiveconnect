package com.assistiveconnect.notification;

import com.assistiveconnect.entity.DeliveryStatus;
import com.assistiveconnect.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
public class NotificationDispatcher {

    private final NotificationSender sender;
    private final NotificationRepository notificationRepository;

    // Runs on a background thread, and only after the SOS transaction has committed
    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onCreated(NotificationCreatedEvent event) {
        DeliveryStatus status;
        String error = null;
        try {
            sender.send(event.phone(), event.email(), event.subject(), event.body());
            status = DeliveryStatus.SENT;
        } catch (Exception e) {
            status = DeliveryStatus.FAILED;
            error = e.getMessage();
            log.error("Failed to send notification {}: {}", event.notificationId(), e.getMessage());
        }

        final DeliveryStatus finalStatus = status;
        final String finalError = (error != null && error.length() > 500) ? error.substring(0, 500) : error;
        notificationRepository.findById(event.notificationId()).ifPresent(n -> {
            n.setStatus(finalStatus);
            n.setError(finalError);
            notificationRepository.save(n);
        });
    }
}