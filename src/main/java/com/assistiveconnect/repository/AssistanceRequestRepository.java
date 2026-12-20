package com.assistiveconnect.repository;

import com.assistiveconnect.entity.AssistanceRequest;
import com.assistiveconnect.entity.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import com.assistiveconnect.entity.User;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;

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

    // One atomic step: assign the request only if it is still PENDING.
// Returns 1 if this caregiver won, 0 if someone else got there first.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AssistanceRequest r set r.caregiver = :caregiver, r.status = :assigned, r.updatedAt = :now "
            + "where r.id = :id and r.status = :pending")
    int assignIfPending(@Param("id") Long id,
                        @Param("caregiver") User caregiver,
                        @Param("assigned") RequestStatus assigned,
                        @Param("pending") RequestStatus pending,
                        @Param("now") Instant now);

}