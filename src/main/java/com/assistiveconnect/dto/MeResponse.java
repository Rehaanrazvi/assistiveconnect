package com.assistiveconnect.dto;

import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import lombok.Getter;

@Getter
public class MeResponse {
    private final String name;
    private final String email;
    private final Role role;
    private final boolean emailVerified;

    public MeResponse(User u) {
        this.name = u.getName();
        this.email = u.getEmail();
        this.role = u.getRole();
        this.emailVerified = u.isEmailVerified();
    }
}