package com.assistiveconnect.dto;

import com.assistiveconnect.entity.AssistanceRequest;
import com.assistiveconnect.entity.RequestStatus;
import lombok.Getter;

import java.time.Instant;

@Getter
public class AssistanceRequestResponse {
    private final Long id;
    private final Long requesterId;
    private final String requesterName;
    private final Long caregiverId;
    private final String caregiverName;
    private final String category;
    private final String description;
    private final RequestStatus status;
    private final Instant createdAt;
    private final Instant updatedAt;

    public AssistanceRequestResponse(AssistanceRequest r) {
        this.id = r.getId();
        this.requesterId = r.getRequester().getId();
        this.requesterName = r.getRequester().getName();
        this.caregiverId = r.getCaregiver() != null ? r.getCaregiver().getId() : null;
        this.caregiverName = r.getCaregiver() != null ? r.getCaregiver().getName() : null;
        this.category = r.getCategory();
        this.description = r.getDescription();
        this.status = r.getStatus();
        this.createdAt = r.getCreatedAt();
        this.updatedAt = r.getUpdatedAt();
    }
}