package com.assistiveconnect.dto;

import com.assistiveconnect.entity.EmergencyContact;
import lombok.Getter;

@Getter
public class EmergencyContactResponse {
    private final Long id;
    private final String name;
    private final String phone;
    private final String relationship;
    private final String email;
    private final boolean primaryContact;

    public EmergencyContactResponse(EmergencyContact contact) {
        this.id = contact.getId();
        this.name = contact.getName();
        this.phone = contact.getPhone();
        this.relationship = contact.getRelationship();
        this.email = contact.getEmail();
        this.primaryContact = contact.isPrimaryContact();
    }
}