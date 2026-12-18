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
public class PasswordResetEmailListener {

    private final NotificationSender sender;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onRequested(PasswordResetEmailEvent event) {
        try {
            sender.send(null, event.email(), "Reset your AssistiveConnect password",
                    "Hello,\n\n"
                            + "We received a request to reset the password for this AssistiveConnect account. "
                            + "To choose a new password, open this link (it works once and expires in 1 hour):\n\n"
                            + event.link()
                            + "\n\nIf you did not ask for this, ignore this email. Your password will stay the same.");
        } catch (Exception e) {
            log.error("Could not send password reset email: {}", e.getMessage());
        }
    }
}