package com.assistiveconnect.controller;

import com.assistiveconnect.dto.AccessibilityProfileRequest;
import com.assistiveconnect.dto.AccessibilityProfileResponse;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.AccessibilityProfileService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users/profile")
@RequiredArgsConstructor
public class AccessibilityProfileController {

    private final AccessibilityProfileService profileService;

    @GetMapping
    public ResponseEntity<AccessibilityProfileResponse> getMyProfile(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(profileService.getMyProfile(currentUser));
    }

    @PutMapping
    public ResponseEntity<AccessibilityProfileResponse> upsertMyProfile(
            @AuthenticationPrincipal User currentUser,
            @RequestBody AccessibilityProfileRequest request) {
        return ResponseEntity.ok(profileService.createOrUpdateMyProfile(currentUser, request));
    }

    @DeleteMapping
    public ResponseEntity<Void> deleteMyProfile(@AuthenticationPrincipal User currentUser) {
        profileService.deleteMyProfile(currentUser);
        return ResponseEntity.noContent().build();
    }
}