package com.assistiveconnect.controller;

import com.assistiveconnect.dto.RoleUpdateRequest;
import com.assistiveconnect.dto.UserSummaryResponse;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping
    public ResponseEntity<List<UserSummaryResponse>> listUsers() {
        return ResponseEntity.ok(adminService.listUsers());
    }

    @PatchMapping("/{id}/role")
    public ResponseEntity<UserSummaryResponse> changeRole(
            @AuthenticationPrincipal User admin,
            @PathVariable Long id,
            @Valid @RequestBody RoleUpdateRequest body) {
        return ResponseEntity.ok(adminService.changeRole(admin, id, body.getRole()));
    }
}