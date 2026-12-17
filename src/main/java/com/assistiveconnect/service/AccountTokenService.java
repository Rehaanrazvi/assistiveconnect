package com.assistiveconnect.service;

import com.assistiveconnect.entity.AccountToken;
import com.assistiveconnect.entity.TokenPurpose;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.notification.VerificationEmailEvent;
import com.assistiveconnect.repository.AccountTokenRepository;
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
import com.assistiveconnect.repository.UserRepository;

@Service
@RequiredArgsConstructor
@Transactional
public class AccountTokenService {
    private static final Duration RESEND_COOLDOWN = Duration.ofMinutes(2);
    private final AccountTokenRepository tokenRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final SecureRandom random = new SecureRandom();
    private final UserRepository userRepository;

    @Value("${app.base-url}")
    private String baseUrl;

    public void sendVerification(User user) {
        // A new link cancels any older unused ones
        tokenRepository.findByUserIdAndPurposeAndUsedAtIsNull(user.getId(), TokenPurpose.EMAIL_VERIFICATION)
                .forEach(t -> t.setExpiresAt(Instant.now()));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        tokenRepository.save(AccountToken.builder()
                .user(user)
                .tokenHash(hash(token))
                .purpose(TokenPurpose.EMAIL_VERIFICATION)
                .expiresAt(Instant.now().plus(Duration.ofHours(24)))
                .build());

        eventPublisher.publishEvent(new VerificationEmailEvent(
                user.getEmail(), baseUrl + "/verify.html?token=" + token));
    }
    // Does nothing, silently, if the email is unknown, already verified, or asked for too recently.
// The caller gives the same answer in every case, so nobody can use this to find out who has an account.
    public void resendVerification(String email) {
        userRepository.findByEmail(email)
                .filter(u -> !u.isEmailVerified())
                .filter(u -> tokenRepository
                        .findFirstByUserIdAndPurposeOrderByCreatedAtDesc(u.getId(), TokenPurpose.EMAIL_VERIFICATION)
                        .filter(t -> t.getCreatedAt().isAfter(Instant.now().minus(RESEND_COOLDOWN)))
                        .isEmpty())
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
    static String hash(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}