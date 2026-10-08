package com.assistiveconnect.controller;

import com.assistiveconnect.dto.AssistanceRequestCreate;
import com.assistiveconnect.dto.AssistanceRequestResponse;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.AssistanceRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
public class AssistanceRequestController {

    private final AssistanceRequestService requestService;

    @PostMapping
    public ResponseEntity<AssistanceRequestResponse> create(
            @AuthenticationPrincipal User currentUser,
            @Valid @RequestBody AssistanceRequestCreate request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(requestService.create(currentUser, request));
    }

    @GetMapping
    public ResponseEntity<List<AssistanceRequestResponse>> getMyRequests(@AuthenticationPrincipal User currentUser) {
        return ResponseEntity.ok(requestService.getMyRequests(currentUser));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<AssistanceRequestResponse> cancel(
            @AuthenticationPrincipal User currentUser,
            @PathVariable Long id) {
        return ResponseEntity.ok(requestService.cancel(currentUser, id));
    }
}