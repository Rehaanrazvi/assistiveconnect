package com.assistiveconnect.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "emergency_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EmergencyEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private Double latitude;     // optional, sent by the browser's location API
    private Double longitude;

    @Column(length = 500)
    private String message;      // optional note from the user

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EmergencyStatus status;

    @Column(nullable = false, updatable = false)
    private Instant triggeredAt;

    private Instant resolvedAt;

    @PrePersist
    protected void onCreate() {
        this.triggeredAt = Instant.now();
        if (this.status == null) {
            this.status = EmergencyStatus.ACTIVE;
        }
    }
}