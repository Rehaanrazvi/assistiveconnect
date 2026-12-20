package com.assistiveconnect.repository;

import com.assistiveconnect.entity.AssistanceRequest;
import com.assistiveconnect.entity.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AssistanceRequestRepository extends JpaRepository<AssistanceRequest, Long> {

    List<AssistanceRequest> findByRequesterIdOrderByCreatedAtDesc(Long requesterId);

    Optional<AssistanceRequest> findByIdAndRequesterId(Long id, Long requesterId);

    List<AssistanceRequest> findByStatusOrderByCreatedAtAsc(RequestStatus status);

    List<AssistanceRequest> findByCaregiverIdOrderByCreatedAtDesc(Long caregiverId);

    Optional<AssistanceRequest> findByIdAndCaregiverId(Long id, Long caregiverId);

    long countByStatus(RequestStatus status);

    long countByCaregiverIdAndStatus(Long caregiverId, RequestStatus status);

    void deleteByRequesterId(Long requesterId);

    // Requests with this status, but only from the given users
    List<AssistanceRequest> findByStatusAndRequesterIdInOrderByCreatedAtAsc(RequestStatus status, Collection<Long> requesterIds);

    long countByStatusAndRequesterIdIn(RequestStatus status, Collection<Long> requesterIds);

}