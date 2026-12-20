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
public class CaregiverInvitationListener {

    private final NotificationSender sender;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onInvited(CaregiverInvitationEvent event) {
        try {
            sender.send(null, event.email(), "You have been invited as a caregiver on AssistiveConnect",
                    "Hello,\n\n"
                            + event.inviterName() + " would like to add you as a caregiver on AssistiveConnect, "
                            + "so you can help with their assistance requests.\n\n"
                            + "If you know them and want to help, sign in or create a caregiver account using this "
                            + "same email address, then accept the invitation:\n\n"
                            + event.link()
                            + "\n\nThe invitation expires in 7 days. If you do not know this person, "
                            + "ignore this email. Nothing will happen.");
        } catch (Exception e) {
            log.error("Could not send caregiver invitation email: {}", e.getMessage());
        }
    }
}