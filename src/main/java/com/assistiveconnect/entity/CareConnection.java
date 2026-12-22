package com.assistiveconnect.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.Locale;

@Entity
@Table(name = "care_connection", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"user_id", "invitee_email"})
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CareConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The person who needs assistance and sent the invitation
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // Empty until the invited person accepts
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "caregiver_id")
    private User caregiver;

    // Who was invited. Always stored in lower case, so one person cannot be invited twice
    @Column(name = "invitee_email", nullable = false)
    private String inviteeEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ConnectionStatus status = ConnectionStatus.PENDING;

    @Column(nullable = false)
    private Instant expiresAt;

    // When the latest invitation email was sent (used for the 24-hour cooldown and the daily limit)
    @Column(nullable = false)
    private Instant invitedAt;

    private Instant respondedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        if (this.invitedAt == null) {
            this.invitedAt = this.createdAt;
        }
        normalizeEmail();
    }

    @PreUpdate
    protected void onUpdate() {
        normalizeEmail();
    }

    private void normalizeEmail() {
        if (inviteeEmail != null) {
            inviteeEmail = inviteeEmail.trim().toLowerCase(Locale.ROOT);
        }
    }
}