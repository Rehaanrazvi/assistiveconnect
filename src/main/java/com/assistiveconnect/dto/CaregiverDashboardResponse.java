package com.assistiveconnect.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CaregiverDashboardResponse {
    private final long pendingRequests;   // waiting for any caregiver to accept
    private final long assigned;          // accepted by me, not started
    private final long inProgress;        // I'm working on these
    private final long completed;         // I've finished
}