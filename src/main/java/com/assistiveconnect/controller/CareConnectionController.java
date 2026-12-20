package com.assistiveconnect.controller;

import com.assistiveconnect.dto.CareConnectionResponse;
import com.assistiveconnect.dto.InviteCaregiverRequest;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.CareConnectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/connections")
@RequiredArgsConstructor
public class CareConnectionController {

    private final CareConnectionService connectionService;

    @GetMapping
    public ResponseEntity<List<CareConnectionResponse>> myConnections(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(connectionService.getMyConnections(user));
    }

    @PostMapping("/invite")
    public ResponseEntity<CareConnectionResponse> invite(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody InviteCaregiverRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(connectionService.invite(user, request.getContactId()));
    }
}