package com.assistiveconnect.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.notifications.mode", havingValue = "email")
public class EmailSender implements NotificationSender {

    private final JavaMailSender mailSender;

    @Value("${app.notifications.from}")
    private String from;

    @Override
    public void send(String phone, String email, String subject, String body) {
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("This contact has no email address");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
        log.info("Email sent to {}", email);
    }
}