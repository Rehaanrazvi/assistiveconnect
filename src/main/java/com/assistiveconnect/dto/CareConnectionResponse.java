package com.assistiveconnect.dto;

import com.assistiveconnect.entity.CareConnection;
import com.assistiveconnect.entity.ConnectionStatus;
import lombok.Getter;

import java.time.Instant;

@Getter
public class CareConnectionResponse {
    private final Long id;
    private final String inviteeEmail;
    private final ConnectionStatus status;
    private final Instant invitedAt;
    private final Instant expiresAt;
    private final boolean expired;

    public CareConnectionResponse(CareConnection c) {
        this.id = c.getId();
        this.inviteeEmail = c.getInviteeEmail();
        this.status = c.getStatus();
        this.invitedAt = c.getInvitedAt();
        this.expiresAt = c.getExpiresAt();
        this.expired = c.getStatus() == ConnectionStatus.PENDING && c.getExpiresAt().isBefore(Instant.now());
    }
}