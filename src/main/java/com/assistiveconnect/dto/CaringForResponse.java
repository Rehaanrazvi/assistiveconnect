package com.assistiveconnect.dto;

import com.assistiveconnect.entity.CareConnection;
import lombok.Getter;

import java.time.Instant;

@Getter
public class CaringForResponse {
    private final Long id;                 // the connection id (used to leave)
    private final String userName;
    private final Instant connectedSince;

    public CaringForResponse(CareConnection c) {
        this.id = c.getId();
        this.userName = c.getUser().getName();
        this.connectedSince = c.getRespondedAt();
    }
}