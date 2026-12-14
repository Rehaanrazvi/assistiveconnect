package com.assistiveconnect.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@Slf4j
@RequiredArgsConstructor
public class VerificationEmailListener {

    private final NotificationSender sender;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRequested(VerificationEmailEvent event) {
        try {
            sender.send(null, event.email(), "Verify your AssistiveConnect email",
                    "Open this link to verify your email. It expires in 24 hours:\n" + event.link());
        } catch (Exception e) {
            log.error("Could not send verification email: {}", e.getMessage());
        }
    }
}