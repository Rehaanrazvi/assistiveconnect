package com.assistiveconnect.service;

import com.assistiveconnect.dto.AssistanceRequestCreate;
import com.assistiveconnect.dto.AssistanceRequestResponse;
import com.assistiveconnect.entity.AssistanceRequest;
import com.assistiveconnect.entity.RequestStatus;
import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.AccessibilityProfileRepository;
import com.assistiveconnect.repository.AssistanceRequestRepository;
import com.assistiveconnect.repository.EmergencyContactRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistanceRequestServiceTest {

    @Mock
    private AssistanceRequestRepository requestRepository;
    @Mock
    private AccessibilityProfileRepository profileRepository;
    @Mock
    private EmergencyContactRepository contactRepository;

    @InjectMocks
    private AssistanceRequestService service;

    private User requester;
    private User caregiver;

    @BeforeEach
    void setUp() {
        requester = User.builder().id(1L).name("Asha").email("asha@test.com").role(Role.USER).build();
        caregiver = User.builder().id(2L).name("Ravi").email("ravi@test.com").role(Role.CAREGIVER).build();
    }

    // A request in the given status, owned by `requester`, assigned to `caregiver` when asked
    private AssistanceRequest request(RequestStatus status, boolean assigned) {
        return AssistanceRequest.builder()
                .id(10L)
                .requester(requester)
                .caregiver(assigned ? caregiver : null)
                .category("Mobility")
                .description("Need help")
                .status(status)
                .build();
    }

    // ---------- create ----------

    @Test
    void create_savesNewRequestAsPending() {
        AssistanceRequestCreate body = new AssistanceRequestCreate();
        body.setCategory("Medical");
        body.setDescription("Need a ride to the clinic");
        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(i -> i.getArgument(0));

        AssistanceRequestResponse result = service.create(requester, body);

        assertThat(result.getStatus()).isEqualTo(RequestStatus.PENDING);
        assertThat(result.getRequesterName()).isEqualTo("Asha");
        assertThat(result.getCategory()).isEqualTo("Medical");
    }

    // ---------- cancel ----------

    @Test
    void cancel_pendingRequest_becomesCancelled() {
        when(requestRepository.findByIdAndRequesterId(10L, 1L))
                .thenReturn(Optional.of(request(RequestStatus.PENDING, false)));
        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(i -> i.getArgument(0));

        AssistanceRequestResponse result = service.cancel(requester, 10L);

        assertThat(result.getStatus()).isEqualTo(RequestStatus.CANCELLED);
    }

    @Test
    void cancel_inProgressRequest_isRejected() {
        when(requestRepository.findByIdAndRequesterId(10L, 1L))
                .thenReturn(Optional.of(request(RequestStatus.IN_PROGRESS, true)));

        assertThatThrownBy(() -> service.cancel(requester, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Only pending or assigned requests can be cancelled");
        verify(requestRepository, never()).save(any());
    }

    @Test
    void cancel_someoneElsesRequest_isNotFound() {
        // The query is scoped to the logged-in user, so another user's id finds nothing
        when(requestRepository.findByIdAndRequesterId(10L, 99L)).thenReturn(Optional.empty());
        User stranger = User.builder().id(99L).name("Mallory").role(Role.USER).build();

        assertThatThrownBy(() -> service.cancel(stranger, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Request not found");
    }

    // ---------- accept ----------

    @Test
    void accept_pendingRequest_isAssignedToCaregiver() {
        when(requestRepository.findById(10L)).thenReturn(Optional.of(request(RequestStatus.ASSIGNED, false)));
        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(i -> i.getArgument(0));

        AssistanceRequestResponse result = service.accept(caregiver, 10L);

        assertThat(result.getStatus()).isEqualTo(RequestStatus.ASSIGNED);
        assertThat(result.getCaregiverName()).isEqualTo("Ravi");
    }

    @Test
    void accept_alreadyAssignedRequest_isRejected() {
        when(requestRepository.findById(10L)).thenReturn(Optional.of(request(RequestStatus.ASSIGNED, true)));

        assertThatThrownBy(() -> service.accept(caregiver, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("This request is no longer available");
    }

    // ---------- updateStatus ----------

    @Test
    void updateStatus_assignedToInProgress_isAllowed() {
        when(requestRepository.findByIdAndCaregiverId(10L, 2L))
                .thenReturn(Optional.of(request(RequestStatus.ASSIGNED, true)));
        when(requestRepository.save(any(AssistanceRequest.class))).thenAnswer(i -> i.getArgument(0));

        AssistanceRequestResponse result = service.updateStatus(caregiver, 10L, RequestStatus.IN_PROGRESS);

        assertThat(result.getStatus()).isEqualTo(RequestStatus.IN_PROGRESS);
    }

    @Test
    void updateStatus_caregiverCannotCancel() {
        when(requestRepository.findByIdAndCaregiverId(10L, 2L))
                .thenReturn(Optional.of(request(RequestStatus.ASSIGNED, true)));

        assertThatThrownBy(() -> service.updateStatus(caregiver, 10L, RequestStatus.CANCELLED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Caregivers can only set IN_PROGRESS or COMPLETED");
    }

    @Test
    void updateStatus_closedRequestCannotBeChanged() {
        when(requestRepository.findByIdAndCaregiverId(10L, 2L))
                .thenReturn(Optional.of(request(RequestStatus.COMPLETED, true)));

        assertThatThrownBy(() -> service.updateStatus(caregiver, 10L, RequestStatus.IN_PROGRESS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("This request is already closed");
    }

    @Test
    void updateStatus_requestNotAssignedToThisCaregiver_isNotFound() {
        when(requestRepository.findByIdAndCaregiverId(10L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateStatus(caregiver, 10L, RequestStatus.COMPLETED))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Request not found or not assigned to you");
    }

    // ---------- privacy rule ----------

    @Test
    void requesterDetails_areHiddenOnceRequestIsCompleted() {
        when(requestRepository.findByIdAndCaregiverId(10L, 2L))
                .thenReturn(Optional.of(request(RequestStatus.COMPLETED, true)));

        assertThatThrownBy(() -> service.getRequesterDetails(caregiver, 10L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Details are only available for active requests");
        verify(profileRepository, never()).findByUserId(any());
        verify(contactRepository, never()).findByUserId(any());
    }
}