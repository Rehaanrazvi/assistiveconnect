package com.assistiveconnect.controller;

import com.assistiveconnect.dto.MeResponse;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.service.AccountTokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/users/me")
@RequiredArgsConstructor
public class UserController {

    private final AccountTokenService accountTokenService;

    @GetMapping
    public ResponseEntity<MeResponse> me(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(new MeResponse(user));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(@AuthenticationPrincipal User user) {
        accountTokenService.resendVerification(user);
        return ResponseEntity.ok(Map.of("message", "Verification email sent"));
    }
}