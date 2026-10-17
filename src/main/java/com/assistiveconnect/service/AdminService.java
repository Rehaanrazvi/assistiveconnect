package com.assistiveconnect.service;

import com.assistiveconnect.dto.UserSummaryResponse;
import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class AdminService {

    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public List<UserSummaryResponse> listUsers() {
        return userRepository.findAll().stream().map(UserSummaryResponse::new).toList();
    }

    public UserSummaryResponse changeRole(User admin, Long userId, Role newRole) {
        if (admin.getId().equals(userId)) {
            throw new IllegalArgumentException("You cannot change your own role");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        user.setRole(newRole);
        log.warn("ROLE CHANGED: adminId={} set userId={} to {}", admin.getId(), userId, newRole);
        return new UserSummaryResponse(userRepository.save(user));
    }
}