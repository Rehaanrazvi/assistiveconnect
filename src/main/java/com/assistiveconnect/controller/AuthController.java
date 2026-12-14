package com.assistiveconnect.controller;

import com.assistiveconnect.dto.AuthResponse;
import com.assistiveconnect.dto.LoginRequest;
import com.assistiveconnect.dto.RegisterRequest;
import com.assistiveconnect.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import com.assistiveconnect.dto.VerifyEmailRequest;
import com.assistiveconnect.service.AccountTokenService;
import java.util.Map;

/**
 * SRS API Requirements (section 8):
 *   POST /api/auth/register
 *   POST /api/auth/login
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    private final AccountTokenService accountTokenService;

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(@Valid @RequestBody VerifyEmailRequest request) {
        accountTokenService.verifyEmail(request.getToken());
        return ResponseEntity.ok(Map.of("message", "Email verified"));
    }
}
