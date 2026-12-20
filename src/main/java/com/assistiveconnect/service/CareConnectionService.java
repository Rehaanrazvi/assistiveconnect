package com.assistiveconnect.service;

import com.assistiveconnect.dto.CareConnectionResponse;
import com.assistiveconnect.entity.CareConnection;
import com.assistiveconnect.entity.ConnectionStatus;
import com.assistiveconnect.entity.EmergencyContact;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.exception.TooManyRequestsException;
import com.assistiveconnect.notification.CaregiverInvitationEvent;
import com.assistiveconnect.repository.CareConnectionRepository;
import com.assistiveconnect.repository.EmergencyContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import com.assistiveconnect.dto.InvitationResponse;

@Service
@RequiredArgsConstructor
@Transactional
public class CareConnectionService {

    private static final Duration INVITATION_LIFETIME = Duration.ofDays(7);
    private static final Duration INVITE_COOLDOWN = Duration.ofHours(24);
    private static final int MAX_INVITATIONS_PER_DAY = 10;

    private final CareConnectionRepository connectionRepository;
    private final EmergencyContactRepository contactRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Value("${app.base-url}")
    private String baseUrl;

    @Transactional(readOnly = true)
    public List<CareConnectionResponse> getMyConnections(User user) {
        return connectionRepository.findByUserIdOrderByCreatedAtDesc(user.getId())
                .stream().map(CareConnectionResponse::new).toList();
    }

    public CareConnectionResponse invite(User user, Long contactId) {
        // Ownership by query: only the user's own contacts can be found
        EmergencyContact contact = contactRepository.findByIdAndUserId(contactId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Emergency contact not found"));

        String email = contact.getEmail() == null ? "" : contact.getEmail().trim().toLowerCase(Locale.ROOT);
        if (email.isEmpty()) {
            throw new IllegalArgumentException(
                    "This contact has no email address. Add one first, so we know where to send the invitation.");
        }
        if (email.equalsIgnoreCase(user.getEmail())) {
            throw new IllegalArgumentException("You cannot invite yourself");
        }

        Instant now = Instant.now();
        CareConnection connection = connectionRepository
                .findByUserIdAndInviteeEmailIgnoreCase(user.getId(), email).orElse(null);

        if (connection != null && connection.getStatus() == ConnectionStatus.ACCEPTED) {
            throw new IllegalArgumentException("This person is already your caregiver");
        }
        if (connection != null && connection.getInvitedAt().isAfter(now.minus(INVITE_COOLDOWN))) {
            throw new IllegalArgumentException(
                    "You invited this person recently. You can send another invitation after 24 hours.");
        }
        if (connectionRepository.countByUserIdAndInvitedAtAfter(user.getId(), now.minus(INVITE_COOLDOWN))
                >= MAX_INVITATIONS_PER_DAY) {
            throw new TooManyRequestsException("You have sent many invitations today. Please try again tomorrow.");
        }

        if (connection == null) {
            connection = CareConnection.builder().user(user).inviteeEmail(email).build();
        }
        // New or re-sent invitation: back to waiting, with a fresh expiry
        connection.setStatus(ConnectionStatus.PENDING);
        connection.setCaregiver(null);
        connection.setRespondedAt(null);
        connection.setInvitedAt(now);
        connection.setExpiresAt(now.plus(INVITATION_LIFETIME));

        CareConnection saved = connectionRepository.save(connection);
        eventPublisher.publishEvent(new CaregiverInvitationEvent(email, user.getName(), baseUrl + "/index.html"));
        return new CareConnectionResponse(saved);
    }
    @Transactional(readOnly = true)
    public List<InvitationResponse> getInvitationsFor(User caregiver) {
        Instant now = Instant.now();
        return connectionRepository
                .findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(caregiver.getEmail(), ConnectionStatus.PENDING)
                .stream()
                .filter(c -> c.getExpiresAt().isAfter(now))
                .map(InvitationResponse::new)
                .toList();
    }

    public CareConnectionResponse accept(User caregiver, Long connectionId) {
        CareConnection connection = findOpenInvitation(caregiver, connectionId);
        connection.setCaregiver(caregiver);
        connection.setStatus(ConnectionStatus.ACCEPTED);
        connection.setRespondedAt(Instant.now());
        return new CareConnectionResponse(connectionRepository.save(connection));
    }

    public CareConnectionResponse decline(User caregiver, Long connectionId) {
        CareConnection connection = findOpenInvitation(caregiver, connectionId);
        connection.setStatus(ConnectionStatus.DECLINED);
        connection.setRespondedAt(Instant.now());
        return new CareConnectionResponse(connectionRepository.save(connection));
    }

    // The invitation must be addressed to this person's email, still waiting, and not expired
    private CareConnection findOpenInvitation(User caregiver, Long connectionId) {
        CareConnection connection = connectionRepository
                .findByIdAndInviteeEmailIgnoreCase(connectionId, caregiver.getEmail())
                .orElseThrow(() -> new IllegalArgumentException("Invitation not found"));
        if (connection.getStatus() != ConnectionStatus.PENDING) {
            throw new IllegalArgumentException("This invitation has already been answered");
        }
        if (connection.getExpiresAt().isBefore(Instant.now())) {
            throw new IllegalArgumentException("This invitation has expired. Ask the person to invite you again.");
        }
        return connection;
    }
}