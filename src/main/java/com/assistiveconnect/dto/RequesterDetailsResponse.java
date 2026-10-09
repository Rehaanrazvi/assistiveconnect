package com.assistiveconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class RequesterDetailsResponse {
    private final String name;
    private final String phone;
    private final AccessibilityProfileResponse accessibilityProfile; // null if they haven't set one up
    private final List<EmergencyContactResponse> emergencyContacts;
}