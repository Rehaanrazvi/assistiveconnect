package com.assistiveconnect.service;

import com.assistiveconnect.entity.AccountToken;
import com.assistiveconnect.entity.TokenPurpose;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.notification.PasswordResetEmailEvent;
import com.assistiveconnect.notification.VerificationEmailEvent;
import com.assistiveconnect.repository.AccountTokenRepository;
import com.assistiveconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.assistiveconnect.security.LoginAttemptLimiter;

@Service
@RequiredArgsConstructor
@Transactional
public class AccountTokenService {

    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(2);
    private static final Duration VERIFICATION_LIFETIME = Duration.ofHours(24);
    private static final Duration RESET_LIFETIME = Duration.ofHours(1);

    private final AccountTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SecureRandom random = new SecureRandom();
    private final PasswordEncoder passwordEncoder;
    private final LoginAttemptLimiter loginAttemptLimiter;

    @Value("${app.base-url}")
    private String baseUrl;

    // ---------- email verification ----------

    public void sendVerification(User user) {
        String token = createToken(user, TokenPurpose.EMAIL_VERIFICATION, VERIFICATION_LIFETIME);
        eventPublisher.publishEvent(new VerificationEmailEvent(
                user.getEmail(), baseUrl + "/verify.html?token=" + token));
    }

    // Does nothing, silently, if the email is unknown, already verified, or asked for too recently.
    // The caller gives the same answer in every case, so nobody can find out who has an account.
    public void resendVerification(String email) {
        userRepository.findByEmail(email)
                .filter(u -> !u.isEmailVerified())
                .filter(u -> !askedRecently(u, TokenPurpose.EMAIL_VERIFICATION))
                .ifPresent(this::sendVerification);
    }

    public void verifyEmail(String token) {
        AccountToken accountToken = tokenRepository
                .findByTokenHashAndPurpose(hash(token), TokenPurpose.EMAIL_VERIFICATION)
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("This link is invalid or has expired"));

        accountToken.setUsedAt(Instant.now());
        accountToken.getUser().setEmailVerified(true);
    }

    // ---------- password reset ----------

    // Only verified accounts get a link. Same silent behaviour as resendVerification.
    public void requestPasswordReset(String email) {
        userRepository.findByEmail(email)
                .filter(User::isEmailVerified)
                .filter(u -> !askedRecently(u, TokenPurpose.PASSWORD_RESET))
                .ifPresent(u -> {
                    String token = createToken(u, TokenPurpose.PASSWORD_RESET, RESET_LIFETIME);
                    eventPublisher.publishEvent(new PasswordResetEmailEvent(
                            u.getEmail(), baseUrl + "/reset-password.html?token=" + token));
                });
    }
    public void resetPassword(String token, String newPassword) {
        AccountToken accountToken = tokenRepository
                .findByTokenHashAndPurpose(hash(token), TokenPurpose.PASSWORD_RESET)
                .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new IllegalArgumentException("This link is invalid or has expired"));

        User user = accountToken.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        user.setPasswordChangedAt(Instant.now());
        accountToken.setUsedAt(Instant.now());
        loginAttemptLimiter.clear(user.getEmail());
    }

    // ---------- shared helpers ----------

    private String createToken(User user, TokenPurpose purpose, Duration lifetime) {
        // A new link cancels any older unused ones of the same kind
        tokenRepository.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), purpose)
                .forEach(t -> t.setExpiresAt(Instant.now()));

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenRepository.save(AccountToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .purpose(purpose)
                .expiresAt(Instant.now().plus(lifetime))
                .build());
        return token;
    }

    private boolean askedRecently(User user, TokenPurpose purpose) {
        return tokenRepository.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(user.getId(), purpose)
                .filter(t -> t.getCreatedAt().isAfter(Instant.now().minus(RESEND_COOLDOWN)))
                .isPresent();
    }

    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}