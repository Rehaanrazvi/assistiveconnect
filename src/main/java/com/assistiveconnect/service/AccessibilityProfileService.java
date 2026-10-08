package com.assistiveconnect.service;

import com.assistiveconnect.dto.AccessibilityProfileRequest;
import com.assistiveconnect.dto.AccessibilityProfileResponse;
import com.assistiveconnect.entity.AccessibilityProfile;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.AccessibilityProfileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AccessibilityProfileService {

    private final AccessibilityProfileRepository profileRepository;

    public AccessibilityProfileResponse getMyProfile(User currentUser) {
        AccessibilityProfile profile = profileRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("No accessibility profile found. Create one first."));
        return new AccessibilityProfileResponse(profile);
    }

    public AccessibilityProfileResponse createOrUpdateMyProfile(User currentUser, AccessibilityProfileRequest request) {
        AccessibilityProfile profile = profileRepository.findByUserId(currentUser.getId())
                .orElseGet(() -> AccessibilityProfile.builder().user(currentUser).build());

        profile.setDisabilityType(request.getDisabilityType());
        profile.setScreenReaderEnabled(request.isScreenReaderEnabled());
        profile.setHighContrastEnabled(request.isHighContrastEnabled());
        profile.setPreferredTextSize(request.getPreferredTextSize());
        profile.setVoiceInputEnabled(request.isVoiceInputEnabled());
        profile.setAdditionalNotes(request.getAdditionalNotes());

        return new AccessibilityProfileResponse(profileRepository.save(profile));
    }

    public void deleteMyProfile(User currentUser) {
        AccessibilityProfile profile = profileRepository.findByUserId(currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("No accessibility profile found."));
        profileRepository.delete(profile);
    }
}