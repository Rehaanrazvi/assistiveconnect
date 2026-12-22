package com.assistiveconnect.service;

import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UnverifiedAccountCleanupTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private AccountService accountService;

    @InjectMocks
    private UnverifiedAccountCleanup cleanup;

    private final User first = User.builder().id(1L).build();
    private final User second = User.builder().id(2L).build();

    @Test
    void removesEveryStaleUnverifiedAccount() {
        when(userRepository.findByEmailVerifiedFalseAndRoleInAndCreatedAtBefore(
                eq(List.of(Role.USER, Role.CAREGIVER)), any(Instant.class)))
                .thenReturn(List.of(first, second));

        cleanup.removeStaleUnverifiedAccounts();

        verify(accountService).deleteAccount(first);
        verify(accountService).deleteAccount(second);
    }

    @Test
    void oneFailureDoesNotStopTheOthers() {
        when(userRepository.findByEmailVerifiedFalseAndRoleInAndCreatedAtBefore(
                eq(List.of(Role.USER, Role.CAREGIVER)), any(Instant.class)))
                .thenReturn(List.of(first, second));
        doThrow(new RuntimeException("boom")).when(accountService).deleteAccount(first);

        cleanup.removeStaleUnverifiedAccounts();

        verify(accountService).deleteAccount(second);
    }
}