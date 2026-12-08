package com.assistiveconnect.notification;

public interface NotificationSender {
    void send(String phone, String email, String subject, String body);
}