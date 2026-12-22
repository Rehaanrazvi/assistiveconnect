package com.assistiveconnect.dto;

import com.assistiveconnect.entity.CareConnection;
import lombok.Getter;

import java.time.Instant;

@Getter
public class InvitationResponse {
    private final Long id;
    private final String inviterName;
    private final Instant invitedAt;
    private final Instant expiresAt;

    public InvitationResponse(CareConnection c) {
        this.id = c.getId();
        this.inviterName = c.getUser().getName();
        this.invitedAt = c.getInvitedAt();
        this.expiresAt = c.getExpiresAt();
    }
}