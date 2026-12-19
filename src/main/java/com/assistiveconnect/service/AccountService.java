package com.assistiveconnect.service;

import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class AccountService {

    private final UserRepository userRepository;
    private final AccessibilityProfileRepository profileRepository;
    private final EmergencyContactRepository contactRepository;
    private final EmergencyEventRepository eventRepository;
    private final NotificationRepository notificationRepository;
    private final AssistanceRequestRepository requestRepository;
    private final AccountTokenRepository tokenRepository;
    private final CareConnectionRepository connectionRepository;

    public void deleteAccount(User user) {
        Long id = user.getId();
        notificationRepository.deleteByUserId(id);
        tokenRepository.deleteByUserId(id);
        eventRepository.deleteByUserId(id);
        contactRepository.deleteByUserId(id);
        profileRepository.deleteByUserId(id);
        requestRepository.deleteByRequesterId(id);
        connectionRepository.deleteByUserId(id);
        connectionRepository.deleteByCaregiverId(id);
        userRepository.delete(user);
        // Hibernate runs inserts before deletes, so flush now to free the email first
        userRepository.flush();
    }
}