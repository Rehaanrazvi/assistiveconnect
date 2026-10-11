package com.assistiveconnect.controller;

import com.assistiveconnect.dto.EmergencyEventResponse;
import com.assistiveconnect.dto.SosRequest;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.EmergencyService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/emergency")
@RequiredArgsConstructor
public class EmergencyController {

    private final EmergencyService emergencyService;

    @PostMapping("/sos")
    public ResponseEntity<EmergencyEventResponse> sos(
            @AuthenticationPrincipal User currentUser,
            @RequestBody(required = false) SosRequest request) {
        SosRequest body = request != null ? request : new SosRequest();
        return ResponseEntity.status(HttpStatus.CREATED).body(emergencyService.triggerSos(currentUser, body));
    }

    @GetMapping("/events")
    public ResponseEntity<List<EmergencyEventResponse>> myEvents(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(emergencyService.getMyEvents(currentUser));
    }

    @PatchMapping("/events/{id}/resolve")
    public ResponseEntity<EmergencyEventResponse> resolve(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {
        return ResponseEntity.ok(emergencyService.resolve(currentUser, id));
    }
}