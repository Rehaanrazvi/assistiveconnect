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
                    "Hello,\n\n"
                            + "This email address was used to create an AssistiveConnect account. "
                            + "To confirm it, open this link (it expires in 24 hours):\n\n"
                            + event.link()
                            + "\n\nIf you did not try to create an account, do not open the link. "
                            + "Just ignore this email and nothing will happen.");
        } catch (Exception e) {
            log.error("Could not send verification email: {}", e.getMessage());
        }
    }
}