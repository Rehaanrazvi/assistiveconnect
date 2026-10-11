package com.assistiveconnect.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SosRequest {
    private Double latitude;
    private Double longitude;
    private String message;
}