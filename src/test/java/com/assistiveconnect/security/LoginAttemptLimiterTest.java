package com.assistiveconnect.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class LoginAttemptLimiterTest {

    private final LoginAttemptLimiter limiter = new LoginAttemptLimiter();
    private final Instant start = Instant.parse("2026-12-19T10:00:00Z");

    @Test
    void allowsFourWrongPasswordsAndBlocksAfterTheFifth() {
        for (int i = 0; i < 4; i++) {
            limiter.recordFailure("a@test.com", start.plusSeconds(i));
        }
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(10))).isZero();

        limiter.recordFailure("a@test.com", start.plusSeconds(4));
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(10))).isEqualTo(890);
    }

    @Test
    void blockEndsWhenTheOldestFailureAgesOut() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("a@test.com", start);
        }
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(899))).isEqualTo(1);
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(901))).isZero();
    }

    @Test
    void successfulSignInClearsTheCount() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("a@test.com", start);
        }
        limiter.clear("a@test.com");
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(1))).isZero();
    }

    @Test
    void emailsAreCaseInsensitiveAndIndependent() {
        for (int i = 0; i < 5; i++) {
            limiter.recordFailure("A@Test.com", start);
        }
        assertThat(limiter.secondsUntilAllowed("a@test.com", start.plusSeconds(1))).isPositive();
        assertThat(limiter.secondsUntilAllowed("b@test.com", start.plusSeconds(1))).isZero();
    }
}