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
import com.assistiveconnect.dto.ForgotPasswordRequest;
import com.assistiveconnect.dto.ResendVerificationRequest;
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
    public ResponseEntity<Map<String, String>> register(@Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of("message", "Account created. Check your email for a link to verify it, then sign in."));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(@Valid @RequestBody ResendVerificationRequest request) {
        accountTokenService.resendVerification(request.getEmail());
        return ResponseEntity.ok(Map.of("message",
                "If that email has an account waiting for verification, we have sent a new link. You can ask again in a couple of minutes."));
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

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        accountTokenService.requestPasswordReset(request.getEmail());
        return ResponseEntity.ok(Map.of("message",
                "If that email has an account, we have sent a link to reset the password. It works for one hour."));
    }
}
