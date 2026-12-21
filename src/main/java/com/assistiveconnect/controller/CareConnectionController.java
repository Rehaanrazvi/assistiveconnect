package com.assistiveconnect.controller;

import com.assistiveconnect.dto.CareConnectionResponse;
import com.assistiveconnect.dto.CaringForResponse;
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
import com.assistiveconnect.dto.InvitationResponse;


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

    @GetMapping("/invitations")
    public ResponseEntity<List<InvitationResponse>> myInvitations(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(connectionService.getInvitationsFor(user));
    }

    @PostMapping("/{id}/accept")
    public ResponseEntity<CareConnectionResponse> accept(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return ResponseEntity.ok(connectionService.accept(user, id));
    }

    @PostMapping("/{id}/decline")
    public ResponseEntity<CareConnectionResponse> decline(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return ResponseEntity.ok(connectionService.decline(user, id));
    }

    @GetMapping("/caring-for")
    public ResponseEntity<List<CaringForResponse>> caringFor(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(connectionService.getCaringFor(user));
    }

    @PostMapping("/{id}/remove")
    public ResponseEntity<CareConnectionResponse> remove(@AuthenticationPrincipal User user, @PathVariable Long id) {
        return ResponseEntity.ok(connectionService.remove(user, id));
    }
}