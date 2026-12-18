package com.assistiveconnect.notification;

public record PasswordResetEmailEvent(String email, String link) {
}