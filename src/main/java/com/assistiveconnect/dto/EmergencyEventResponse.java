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
    // How many contacts were alerted. Only filled in when the SOS is sent; empty in the history list.
    private final Integer alertedCount;

    public EmergencyEventResponse(EmergencyEvent e) {
        this(e, null);
    }

    public EmergencyEventResponse(EmergencyEvent e, Integer alertedCount) {
        this.id = e.getId();
        this.latitude = e.getLatitude();
        this.longitude = e.getLongitude();
        this.message = e.getMessage();
        this.status = e.getStatus();
        this.triggeredAt = e.getTriggeredAt();
        this.resolvedAt = e.getResolvedAt();
        this.alertedCount = alertedCount;
    }
}