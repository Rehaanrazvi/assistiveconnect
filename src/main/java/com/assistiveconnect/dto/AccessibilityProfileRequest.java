package com.assistiveconnect.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccessibilityProfileRequest {
    private String disabilityType;
    private boolean screenReaderEnabled;
    private boolean highContrastEnabled;
    private String preferredTextSize;
    private boolean voiceInputEnabled;
    private String additionalNotes;
}