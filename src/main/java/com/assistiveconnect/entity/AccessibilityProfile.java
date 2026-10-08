package com.assistiveconnect.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "accessibility_profile")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AccessibilityProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(length = 1000)
    private String disabilityType;

    private boolean screenReaderEnabled;
    private boolean highContrastEnabled;
    private String preferredTextSize;   // e.g. "small", "medium", "large"
    private boolean voiceInputEnabled;

    @Column(length = 1000)
    private String additionalNotes;
}