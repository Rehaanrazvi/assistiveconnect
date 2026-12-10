package com.assistiveconnect.notification;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Sends email through Brevo's HTTPS API. Used in production because free hosts
 * such as Render block outbound SMTP ports.
 */
@Component
@Slf4j
@ConditionalOnProperty(name = "app.notifications.mode", havingValue = "brevo")
public class BrevoEmailSender implements NotificationSender {

    private static final String ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    private final RestClient restClient;

    @Value("${app.notifications.brevo.api-key}")
    private String apiKey;

    @Value("${app.notifications.from}")
    private String from;

    @Value("${app.notifications.from-name:AssistiveConnect}")
    private String fromName;

    public BrevoEmailSender() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public void send(String phone, String email, String subject, String body) {
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("This contact has no email address");
        }

        Map<String, Object> payload = Map.of(
                "sender", Map.of("name", fromName, "email", from),
                "to", List.of(Map.of("email", email)),
                "subject", subject,
                "textContent", body
        );

        // Throws on any 4xx/5xx, which the dispatcher records as FAILED
        restClient.post()
                .uri(ENDPOINT)
                .header("api-key", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .body(payload)
                .retrieve()
                .toBodilessEntity();

        log.info("Email sent via Brevo to {}", email);
    }
}