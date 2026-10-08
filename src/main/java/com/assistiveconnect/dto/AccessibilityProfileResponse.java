package com.assistiveconnect.dto;

import com.assistiveconnect.entity.AccessibilityProfile;
import lombok.Getter;

@Getter
public class AccessibilityProfileResponse {
    private final Long id;
    private final Long userId;
    private final String disabilityType;
    private final boolean screenReaderEnabled;
    private final boolean highContrastEnabled;
    private final String preferredTextSize;
    private final boolean voiceInputEnabled;
    private final String additionalNotes;

    public AccessibilityProfileResponse(AccessibilityProfile profile) {
        this.id = profile.getId();
        this.userId = profile.getUser().getId();
        this.disabilityType = profile.getDisabilityType();
        this.screenReaderEnabled = profile.isScreenReaderEnabled();
        this.highContrastEnabled = profile.isHighContrastEnabled();
        this.preferredTextSize = profile.getPreferredTextSize();
        this.voiceInputEnabled = profile.isVoiceInputEnabled();
        this.additionalNotes = profile.getAdditionalNotes();
    }
}