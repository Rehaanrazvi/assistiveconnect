package com.assistiveconnect.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class InviteCaregiverRequest {

    @NotNull(message = "Contact is required")
    private Long contactId;
}