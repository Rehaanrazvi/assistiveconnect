package com.assistiveconnect.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@ConditionalOnProperty(name = "app.notifications.mode", havingValue = "log", matchIfMissing = true)
public class LogSender implements NotificationSender {

    @Override
    public void send(String phone, String email, String subject, String body) {
        log.info("NOTIFICATION to phone={} email={}: {}", phone, email, body);
    }
}