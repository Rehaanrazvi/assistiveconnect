package com.assistiveconnect.service;

import com.assistiveconnect.dto.*;
import com.assistiveconnect.entity.AssistanceRequest;
import com.assistiveconnect.entity.RequestStatus;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.AccessibilityProfileRepository;
import com.assistiveconnect.repository.AssistanceRequestRepository;
import com.assistiveconnect.repository.EmergencyContactRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import com.assistiveconnect.entity.ConnectionStatus;
import com.assistiveconnect.repository.CareConnectionRepository;


@Service
@RequiredArgsConstructor
@Transactional
public class AssistanceRequestService {

    private final AssistanceRequestRepository requestRepository;
    private final AccessibilityProfileRepository profileRepository;
    private final EmergencyContactRepository contactRepository;
    private final CareConnectionRepository connectionRepository;
    // ---------- USER side ----------

    public AssistanceRequestResponse create(User currentUser, AssistanceRequestCreate req) {
        AssistanceRequest request = AssistanceRequest.builder()
                .requester(currentUser)
                .category(req.getCategory())
                .description(req.getDescription())
                .status(RequestStatus.PENDING)
                .build();
        return new AssistanceRequestResponse(requestRepository.save(request));
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequestResponse> getMyRequests(User currentUser) {
        return requestRepository.findByRequesterIdOrderByCreatedAtDesc(currentUser.getId())
                .stream().map(AssistanceRequestResponse::new).toList();
    }

    public AssistanceRequestResponse cancel(User currentUser, Long requestId) {
        AssistanceRequest request = requestRepository.findByIdAndRequesterId(requestId, currentUser.getId())
                .orElseThrow(() -> new IllegalArgumentException("Request not found"));

        if (request.getStatus() != RequestStatus.PENDING && request.getStatus() != RequestStatus.ASSIGNED) {
            throw new IllegalArgumentException("Only pending or assigned requests can be cancelled");
        }
        request.setStatus(RequestStatus.CANCELLED);
        return new AssistanceRequestResponse(requestRepository.save(request));
    }

    // ---------- CAREGIVER side ----------

    @Transactional(readOnly = true)
    public List<AssistanceRequestResponse> getPendingRequests(User caregiver) {
        List<Long> userIds = connectedUserIds(caregiver);
        if (userIds.isEmpty()) {
            return List.of();
        }
        return requestRepository.findByStatusAndRequesterIdInOrderByCreatedAtAsc(RequestStatus.PENDING, userIds)
                .stream().map(AssistanceRequestResponse::new).toList();
    }

    @Transactional(readOnly = true)
    public List<AssistanceRequestResponse> getMyAssignedRequests(User caregiver) {
        return requestRepository.findByCaregiverIdOrderByCreatedAtDesc(caregiver.getId())
                .stream().map(AssistanceRequestResponse::new).toList();
    }

    @Transactional(readOnly = true)
    public CaregiverDashboardResponse getDashboard(User caregiver) {
        List<Long> userIds = connectedUserIds(caregiver);
        long pending = userIds.isEmpty() ? 0
                : requestRepository.countByStatusAndRequesterIdIn(RequestStatus.PENDING, userIds);
        return new CaregiverDashboardResponse(
                pending,
                requestRepository.countByCaregiverIdAndStatus(caregiver.getId(), RequestStatus.ASSIGNED),
                requestRepository.countByCaregiverIdAndStatus(caregiver.getId(), RequestStatus.IN_PROGRESS),
                requestRepository.countByCaregiverIdAndStatus(caregiver.getId(), RequestStatus.COMPLETED)
        );
    }

    public AssistanceRequestResponse accept(User caregiver, Long requestId) {
        AssistanceRequest request = requestRepository.findById(requestId)
                .orElseThrow(() -> new IllegalArgumentException("Request not found"));

        // Only a caregiver that this user has accepted may take the request
        boolean connected = connectionRepository.existsByUserIdAndCaregiverIdAndStatus(
                request.getRequester().getId(), caregiver.getId(), ConnectionStatus.ACCEPTED);
        if (!connected) {
            throw new IllegalArgumentException("Request not found");
        }

        if (request.getStatus() != RequestStatus.PENDING) {
            throw new IllegalArgumentException("This request is no longer available");
        }
        // The check above is only a quick, friendly answer. The real guard is this single
        // atomic update: if another caregiver got there first, it changes 0 rows.
        int updated = requestRepository.assignIfPending(
                requestId, caregiver, RequestStatus.ASSIGNED, RequestStatus.PENDING, Instant.now());
        if (updated == 0) {
            throw new IllegalArgumentException("This request is no longer available");
        }
        return new AssistanceRequestResponse(requestRepository.findById(requestId).orElseThrow());
    }

    public AssistanceRequestResponse updateStatus(User caregiver, Long requestId, RequestStatus newStatus) {
        AssistanceRequest request = requestRepository.findByIdAndCaregiverId(requestId, caregiver.getId())
                .orElseThrow(() -> new IllegalArgumentException("Request not found or not assigned to you"));

        if (newStatus != RequestStatus.IN_PROGRESS && newStatus != RequestStatus.COMPLETED) {
            throw new IllegalArgumentException("Caregivers can only set IN_PROGRESS or COMPLETED");
        }
        if (request.getStatus() == RequestStatus.CANCELLED || request.getStatus() == RequestStatus.COMPLETED) {
            throw new IllegalArgumentException("This request is already closed");
        }
        request.setStatus(newStatus);
        return new AssistanceRequestResponse(requestRepository.save(request));
    }
    @Transactional(readOnly = true)
    public RequesterDetailsResponse getRequesterDetails(User caregiver, Long requestId) {
        AssistanceRequest request = requestRepository.findByIdAndCaregiverId(requestId, caregiver.getId())
                .orElseThrow(() -> new IllegalArgumentException("Request not found or not assigned to you"));

        if (request.getStatus() != RequestStatus.ASSIGNED && request.getStatus() != RequestStatus.IN_PROGRESS) {
            throw new IllegalArgumentException("Details are only available for active requests");
        }

        User requester = request.getRequester();

        AccessibilityProfileResponse profile = profileRepository.findByUserId(requester.getId())
                .map(AccessibilityProfileResponse::new)
                .orElse(null);

        List<EmergencyContactResponse> contacts = contactRepository.findByUserId(requester.getId())
                .stream().map(EmergencyContactResponse::new).toList();

        return new RequesterDetailsResponse(requester.getName(), requester.getPhone(), profile, contacts);
    }

    // Ids of the users who have accepted this person as their caregiver
    private List<Long> connectedUserIds(User caregiver) {
        return connectionRepository.findByCaregiverIdAndStatus(caregiver.getId(), ConnectionStatus.ACCEPTED)
                .stream().map(c -> c.getUser().getId()).toList();
    }
}