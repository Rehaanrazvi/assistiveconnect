package com.assistiveconnect.service;

import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
@Slf4j
@RequiredArgsConstructor
public class UnverifiedAccountCleanup {

    private static final Duration KEEP_FOR = Duration.ofDays(7);
    // Accounts that people create themselves (never ADMIN)
    private static final List<Role> SELF_REGISTERED = List.of(Role.USER, Role.CAREGIVER);
    private final UserRepository userRepository;
    private final AccountService accountService;

    // Every day at 03:30 server time
    @Scheduled(cron = "0 30 3 * * *")
    public void removeStaleUnverifiedAccounts() {
        Instant cutoff = Instant.now().minus(KEEP_FOR);
        List<User> stale = userRepository
                .findByEmailVerifiedFalseAndRoleInAndCreatedAtBefore(SELF_REGISTERED, cutoff);

        int removed = 0;
        for (User user : stale) {
            try {
                accountService.deleteAccount(user);
                removed++;
            } catch (Exception e) {
                log.error("Could not remove unverified account {}: {}", user.getId(), e.getMessage());
            }
        }
        if (removed > 0) {
            log.info("Removed {} unverified accounts older than 7 days", removed);
        }
    }
}