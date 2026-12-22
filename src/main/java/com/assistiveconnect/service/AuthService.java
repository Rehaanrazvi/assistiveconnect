package com.assistiveconnect.service;

import com.assistiveconnect.dto.AuthResponse;
import com.assistiveconnect.dto.LoginRequest;
import com.assistiveconnect.dto.RegisterRequest;
import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.UserRepository;
import com.assistiveconnect.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.assistiveconnect.exception.EmailNotVerifiedException;
import com.assistiveconnect.exception.TooManyRequestsException;
import com.assistiveconnect.security.LoginAttemptLimiter;
import org.springframework.security.authentication.BadCredentialsException;
/**
 * Implements FR-01 (register) and FR-02 (authenticate).
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AccountTokenService accountTokenService;
    private final AccountService accountService;
    private final LoginAttemptLimiter loginAttemptLimiter;

    @Transactional
    public void register(RegisterRequest request) {
        userRepository.findByEmail(request.getEmail()).ifPresent(existing -> {

            // A verified account (or an admin) keeps its email
            if (existing.isEmailVerified() || existing.getRole() == Role.ADMIN) {
                throw new IllegalArgumentException("An account with this email already exists");
            }
            // Nobody proved they own this email, so the real owner may take it over
            accountService.deleteAccount(existing);
        });

        // Only these two can be chosen at sign-up. ADMIN is never available here.
        Role role = "CAREGIVER".equals(request.getAccountType()) ? Role.CAREGIVER : Role.USER;
        User user = User.builder()
                .name(request.getName())
                .email(request.getEmail())
                .password(passwordEncoder.encode(request.getPassword()))
                .phone(request.getPhone())
                .role(role)        // starts unverified
                .build();

        userRepository.save(user);
        accountTokenService.sendVerification(user);
    }

    public AuthResponse login(LoginRequest request) {
        long wait = loginAttemptLimiter.secondsUntilAllowed(request.getEmail());
        if (wait > 0) {
            long minutes = (wait + 59) / 60;
            throw new TooManyRequestsException(
                    "Too many wrong passwords. Please try again in about " + minutes
                            + (minutes == 1 ? " minute" : " minutes") + ", or reset your password.",
                    wait);
        }

        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(request.getEmail(), request.getPassword()));
        } catch (BadCredentialsException e) {
            loginAttemptLimiter.recordFailure(request.getEmail());
            throw e;
        }
        loginAttemptLimiter.clear(request.getEmail());

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invalid email or password"));

        if (!user.isEmailVerified()) {
            throw new EmailNotVerifiedException("Please verify your email first. Check your inbox, or ask for a new link.");
        }

        String token = jwtService.generateToken(user);
        return new AuthResponse(token, user.getEmail(), user.getName(), user.getRole());
    }
}
