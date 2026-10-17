package com.assistiveconnect.dto;

import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import lombok.Getter;

@Getter
public class UserSummaryResponse {
    private final Long id;
    private final String name;
    private final String email;
    private final Role role;

    public UserSummaryResponse(User u) {
        this.id = u.getId();
        this.name = u.getName();
        this.email = u.getEmail();
        this.role = u.getRole();
    }
}