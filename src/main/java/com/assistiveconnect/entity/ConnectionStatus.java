package com.assistiveconnect.entity;

public enum ConnectionStatus {
    PENDING,    // invitation sent, waiting for an answer
    ACCEPTED,   // the caregiver now receives this user's requests
    DECLINED,   // the caregiver said no
    REMOVED     // ended later by either side
}