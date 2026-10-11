package com.assistiveconnect.service;

import com.assistiveconnect.dto.EmergencyEventResponse;
import com.assistiveconnect.dto.SosRequest;
import com.assistiveconnect.entity.EmergencyEvent;
import com.assistiveconnect.entity.EmergencyStatus;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.EmergencyEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class EmergencyService {

    private final EmergencyEventRepository eventRepository;

    public EmergencyEventResponse triggerSos(User currentUser, SosRequest request) {
        EmergencyEvent event = EmergencyEvent.builder()
                .user(currentUser)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .message(request.getMessage())
                .status(EmergencyStatus.ACTIVE)
                .build();

        EmergencyEvent saved = eventRepository.save(event);

        // Audit log, per the SRS requirement to log emergency operations
        log.warn("SOS TRIGGERED: eventId={}, userId={}, lat={}, lng={}",
                saved.getId(), currentUser.getId(), saved.getLatitude(), saved.getLongitude());

        return new EmergencyEventResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<EmergencyEventResponse> getMyEvents(User currentUser) {
        return eventRepository.findByUserIdOrderByTriggeredAtDesc(currentUser.getId())
                .stream().map(EmergencyEventResponse::new).toList();
    }

    public EmergencyEventResponse resolve(User currentUser, Long eventId) {
        EmergencyEvent event = eventRepository.findByIdAndUserId(eventId, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Emergency event not found"));

        if (event.getStatus() == EmergencyStatus.RESOLVED) {
            throw new IllegalArgumentException("This emergency is already resolved");
        }
        event.setStatus(EmergencyStatus.RESOLVED);
        event.setResolvedAt(Instant.now());

        log.info("SOS RESOLVED: eventId={}, userId={}", event.getId(), currentUser.getId());
        return new EmergencyEventResponse(eventRepository.save(event));
    }
}