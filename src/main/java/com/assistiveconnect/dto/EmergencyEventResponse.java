package com.assistiveconnect.dto;

import com.assistiveconnect.entity.EmergencyEvent;
import com.assistiveconnect.entity.EmergencyStatus;
import lombok.Getter;

import java.time.Instant;

@Getter
public class EmergencyEventResponse {
    private final Long id;
    private final Double latitude;
    private final Double longitude;
    private final String message;
    private final EmergencyStatus status;
    private final Instant triggeredAt;
    private final Instant resolvedAt;

    public EmergencyEventResponse(EmergencyEvent e) {
        this.id = e.getId();
        this.latitude = e.getLatitude();
        this.longitude = e.getLongitude();
        this.message = e.getMessage();
        this.status = e.getStatus();
        this.triggeredAt = e.getTriggeredAt();
        this.resolvedAt = e.getResolvedAt();
    }
}