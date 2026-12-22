package com.assistiveconnect.controller;

import com.assistiveconnect.dto.AssistanceRequestResponse;
import com.assistiveconnect.dto.CaregiverDashboardResponse;
import com.assistiveconnect.dto.RequesterDetailsResponse;
import com.assistiveconnect.dto.StatusUpdateRequest;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.AssistanceRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/caregiver/requests")
@RequiredArgsConstructor
public class CaregiverRequestController {

    private final AssistanceRequestService requestService;

    @GetMapping("/pending")
    public ResponseEntity<List<AssistanceRequestResponse>> getPending(@AuthenticationPrincipal User caregiver) {
        return ResponseEntity.ok(requestService.getPendingRequests(caregiver));
    }

    @GetMapping
    public ResponseEntity<List<AssistanceRequestResponse>> getMyAssigned(@AuthenticationPrincipal User caregiver) {
        return ResponseEntity.ok(requestService.getMyAssignedRequests(caregiver));
    }
    @GetMapping("/{id}/requester")
    public ResponseEntity<RequesterDetailsResponse> requesterDetails(
            @AuthenticationPrincipal User caregiver,
            @PathVariable Long id) {
        return ResponseEntity.ok(requestService.getRequesterDetails(caregiver, id));
    }
    @PostMapping("/{id}/accept")
    public ResponseEntity<AssistanceRequestResponse> accept(
            @AuthenticationPrincipal User caregiver,
            @PathVariable Long id) {
        return ResponseEntity.ok(requestService.accept(caregiver, id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<AssistanceRequestResponse> updateStatus(
            @AuthenticationPrincipal User caregiver,
            @PathVariable Long id,
            @Valid @RequestBody StatusUpdateRequest body) {
        return ResponseEntity.ok(requestService.updateStatus(caregiver, id, body.getStatus()));
    }
    @GetMapping("/dashboard")
    public ResponseEntity<CaregiverDashboardResponse> dashboard(@AuthenticationPrincipal User caregiver) {
        return ResponseEntity.ok(requestService.getDashboard(caregiver));
    }
}