package com.assistiveconnect.repository;

import com.assistiveconnect.entity.CareConnection;
import com.assistiveconnect.entity.ConnectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface CareConnectionRepository extends JpaRepository<CareConnection, Long> {

    // Was this person already invited by this user?
    Optional<CareConnection> findByUserIdAndInviteeEmailIgnoreCase(Long userId, String inviteeEmail);

    // Everyone this user has invited, newest first
    List<CareConnection> findByUserIdOrderByCreatedAtDesc(Long userId);

    // Invitations waiting for the person with this email
    List<CareConnection> findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(String inviteeEmail,
                                                                                   ConnectionStatus status);

    // The users a caregiver currently helps
    List<CareConnection> findByCaregiverIdAndStatus(Long caregiverId, ConnectionStatus status);

    boolean existsByUserIdAndCaregiverIdAndStatus(Long userId, Long caregiverId, ConnectionStatus status);

    void deleteByUserId(Long userId);

    void deleteByCaregiverId(Long caregiverId);

    // How many invitations this user sent since the given time
    long countByUserIdAndInvitedAtAfter(Long userId, Instant since);

    // Find an invitation by id, but only if it was sent to this email
    Optional<CareConnection> findByIdAndInviteeEmailIgnoreCase(Long id, String inviteeEmail);
}