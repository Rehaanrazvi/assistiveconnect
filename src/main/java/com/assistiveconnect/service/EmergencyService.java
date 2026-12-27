package com.assistiveconnect.service;

import com.assistiveconnect.dto.EmergencyEventResponse;
import com.assistiveconnect.dto.SosRequest;
import com.assistiveconnect.entity.*;
import com.assistiveconnect.repository.EmergencyContactRepository;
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
    private final EmergencyContactRepository contactRepository;
    private final NotificationService notificationService;

    public EmergencyEventResponse triggerSos(User currentUser, SosRequest request) {
        EmergencyEvent event = EmergencyEvent.builder()
                .user(currentUser)
                .latitude(request.getLatitude())
                .longitude(request.getLongitude())
                .message(request.getMessage())
                .status(EmergencyStatus.ACTIVE)
                .build();

        EmergencyEvent saved = eventRepository.save(event);

        // Audit log. Exact coordinates are deliberately not logged.
        log.warn("SOS TRIGGERED: eventId={}, userId={}, hasLocation={}",
                saved.getId(), currentUser.getId(),
                saved.getLatitude() != null && saved.getLongitude() != null);

        List<EmergencyContact> contacts = contactRepository.findByUserId(currentUser.getId());
        String location = (saved.getLatitude() != null && saved.getLongitude() != null)
                ? " Location: https://maps.google.com/?q=" + saved.getLatitude() + "," + saved.getLongitude()
                : "";
        String text = "EMERGENCY: " + currentUser.getName() + " needs help."
                + (saved.getMessage() != null ? " Note: " + saved.getMessage() : "")
                + location;

        for (EmergencyContact contact : contacts) {
            notificationService.send(currentUser, NotificationType.SOS_ALERT,
                    contact.getPhone(), contact.getEmail(), text);}

        return new EmergencyEventResponse(saved, contacts.size());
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