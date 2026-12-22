package com.assistiveconnect.service;

import com.assistiveconnect.dto.CareConnectionResponse;
import com.assistiveconnect.dto.CaringForResponse;
import com.assistiveconnect.entity.*;
import com.assistiveconnect.exception.TooManyRequestsException;
import com.assistiveconnect.notification.CaregiverInvitationEvent;
import com.assistiveconnect.repository.AssistanceRequestRepository;
import com.assistiveconnect.repository.CareConnectionRepository;
import com.assistiveconnect.repository.EmergencyContactRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.assistiveconnect.dto.InvitationResponse;
import  java.util.List;


@ExtendWith(MockitoExtension.class)
class CareConnectionServiceTest {

    @Mock
    private CareConnectionRepository connectionRepository;
    @Mock
    private EmergencyContactRepository contactRepository;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private AssistanceRequestRepository requestRepository;

    @InjectMocks
    private CareConnectionService service;

    private final User asha = User.builder().id(1L).name("Asha").email("asha@test.com").build();

    private final User ravi = User.builder().id(2L).name("Ravi").email("ravi@test.com").build();

    private CareConnection pendingForRavi(Duration expiresIn) {
        return CareConnection.builder()
                .id(7L).user(asha).inviteeEmail("ravi@test.com").status(ConnectionStatus.PENDING)
                .invitedAt(Instant.now()).expiresAt(Instant.now().plus(expiresIn)).build();
    }

    private CareConnection acceptedWithRavi() {
        return CareConnection.builder()
                .id(7L).user(asha).caregiver(ravi).inviteeEmail("ravi@test.com").status(ConnectionStatus.ACCEPTED)
                .invitedAt(Instant.now()).respondedAt(Instant.now()).expiresAt(Instant.now().plus(Duration.ofDays(7)))
                .build();
    }

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "baseUrl", "http://localhost:8080");
    }

    private EmergencyContact contactWithEmail(String email) {
        return EmergencyContact.builder().id(5L).user(asha).name("Ravi").phone("9999999999").email(email).build();
    }

    private CareConnection existing(ConnectionStatus status, Duration invitedAgo) {
        Instant invitedAt = Instant.now().minus(invitedAgo);
        return CareConnection.builder()
                .user(asha).inviteeEmail("ravi@test.com").status(status)
                .invitedAt(invitedAt).expiresAt(invitedAt.plus(Duration.ofDays(7))).build();
    }

    @Test
    void invite_createsPendingInvitation_andSendsEmail() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("Ravi@Test.com")));
        when(connectionRepository.findByUserIdAndInviteeEmailIgnoreCase(1L, "ravi@test.com"))
                .thenReturn(Optional.empty());
        when(connectionRepository.countByUserIdAndInvitedAtAfter(eq(1L), any(Instant.class))).thenReturn(0L);
        when(connectionRepository.save(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        CareConnectionResponse response = service.invite(asha, 5L);

        assertThat(response.getStatus()).isEqualTo(ConnectionStatus.PENDING);
        assertThat(response.getInviteeEmail()).isEqualTo("ravi@test.com");
        assertThat(response.getExpiresAt()).isAfter(Instant.now().plus(Duration.ofDays(6)));
        verify(eventPublisher).publishEvent(any(CaregiverInvitationEvent.class));
    }

    @Test
    void invite_contactWithoutEmail_isRejected() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail(null)));

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no email");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void invite_ownEmail_isRejected() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("ASHA@test.com")));

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("yourself");
    }

    @Test
    void invite_contactOfAnotherUser_isNotFound() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Emergency contact not found");
    }

    @Test
    void invite_alreadyAccepted_isRejected() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("ravi@test.com")));
        when(connectionRepository.findByUserIdAndInviteeEmailIgnoreCase(1L, "ravi@test.com"))
                .thenReturn(Optional.of(existing(ConnectionStatus.ACCEPTED, Duration.ofDays(30))));

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already your caregiver");
    }

    @Test
    void invite_again_withinTwentyFourHours_isRejected() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("ravi@test.com")));
        when(connectionRepository.findByUserIdAndInviteeEmailIgnoreCase(1L, "ravi@test.com"))
                .thenReturn(Optional.of(existing(ConnectionStatus.PENDING, Duration.ofHours(1))));

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("recently");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void invite_afterCooldown_resetsADeclinedInvitation() {
        CareConnection declined = existing(ConnectionStatus.DECLINED, Duration.ofDays(2));
        declined.setCaregiver(User.builder().id(9L).build());
        declined.setRespondedAt(Instant.now().minus(Duration.ofDays(2)));

        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("ravi@test.com")));
        when(connectionRepository.findByUserIdAndInviteeEmailIgnoreCase(1L, "ravi@test.com"))
                .thenReturn(Optional.of(declined));
        when(connectionRepository.countByUserIdAndInvitedAtAfter(eq(1L), any(Instant.class))).thenReturn(0L);
        when(connectionRepository.save(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        service.invite(asha, 5L);

        assertThat(declined.getStatus()).isEqualTo(ConnectionStatus.PENDING);
        assertThat(declined.getCaregiver()).isNull();
        assertThat(declined.getRespondedAt()).isNull();
        assertThat(declined.getInvitedAt()).isAfter(Instant.now().minus(Duration.ofMinutes(1)));
        verify(eventPublisher).publishEvent(any(CaregiverInvitationEvent.class));
    }

    @Test
    void invite_whenDailyLimitReached_isRejected() {
        when(contactRepository.findByIdAndUserId(5L, 1L)).thenReturn(Optional.of(contactWithEmail("ravi@test.com")));
        when(connectionRepository.findByUserIdAndInviteeEmailIgnoreCase(1L, "ravi@test.com"))
                .thenReturn(Optional.empty());
        when(connectionRepository.countByUserIdAndInvitedAtAfter(eq(1L), any(Instant.class))).thenReturn(10L);

        assertThatThrownBy(() -> service.invite(asha, 5L))
                .isInstanceOf(TooManyRequestsException.class);
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void invitations_listsOnlyThoseNotExpired() {
        when(connectionRepository.findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(
                "ravi@test.com", ConnectionStatus.PENDING))
                .thenReturn(List.of(pendingForRavi(Duration.ofDays(3)), pendingForRavi(Duration.ofDays(-1))));

        List<InvitationResponse> result = service.getInvitationsFor(ravi);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInviterName()).isEqualTo("Asha");
    }

    @Test
    void accept_linksTheCaregiver() {
        CareConnection connection = pendingForRavi(Duration.ofDays(3));
        when(connectionRepository.findByIdAndInviteeEmailIgnoreCase(7L, "ravi@test.com"))
                .thenReturn(Optional.of(connection));
        when(connectionRepository.save(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        CareConnectionResponse response = service.accept(ravi, 7L);

        assertThat(response.getStatus()).isEqualTo(ConnectionStatus.ACCEPTED);
        assertThat(connection.getCaregiver()).isSameAs(ravi);
        assertThat(connection.getRespondedAt()).isNotNull();
    }

    @Test
    void accept_invitationForSomeoneElse_isNotFound() {
        when(connectionRepository.findByIdAndInviteeEmailIgnoreCase(7L, "ravi@test.com"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(ravi, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invitation not found");
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void accept_expiredInvitation_isRejected() {
        CareConnection connection = pendingForRavi(Duration.ofDays(-1));
        when(connectionRepository.findByIdAndInviteeEmailIgnoreCase(7L, "ravi@test.com"))
                .thenReturn(Optional.of(connection));

        assertThatThrownBy(() -> service.accept(ravi, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("expired");
        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.PENDING);
        verify(connectionRepository, never()).save(any());
    }

    @Test
    void accept_alreadyAnswered_isRejected() {
        CareConnection connection = pendingForRavi(Duration.ofDays(3));
        connection.setStatus(ConnectionStatus.ACCEPTED);
        when(connectionRepository.findByIdAndInviteeEmailIgnoreCase(7L, "ravi@test.com"))
                .thenReturn(Optional.of(connection));

        assertThatThrownBy(() -> service.accept(ravi, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already been answered");
    }

    @Test
    void decline_marksDeclined_andLinksNoCaregiver() {
        CareConnection connection = pendingForRavi(Duration.ofDays(3));
        when(connectionRepository.findByIdAndInviteeEmailIgnoreCase(7L, "ravi@test.com"))
                .thenReturn(Optional.of(connection));
        when(connectionRepository.save(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        service.decline(ravi, 7L);

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.DECLINED);
        assertThat(connection.getCaregiver()).isNull();
        assertThat(connection.getRespondedAt()).isNotNull();
    }
    @Test
    void remove_byTheUser_endsConnection_andReleasesUnfinishedRequests() {
        CareConnection connection = acceptedWithRavi();
        when(connectionRepository.findById(7L)).thenReturn(Optional.of(connection));
        when(connectionRepository.saveAndFlush(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        CareConnectionResponse response = service.remove(asha, 7L);

        assertThat(response.getStatus()).isEqualTo(ConnectionStatus.REMOVED);
        verify(requestRepository).releaseUnfinished(eq(1L), eq(2L), eq(RequestStatus.PENDING),
                eq(List.of(RequestStatus.ASSIGNED, RequestStatus.IN_PROGRESS)), any(Instant.class));
    }

    @Test
    void remove_byTheCaregiver_isAllowed() {
        CareConnection connection = acceptedWithRavi();
        when(connectionRepository.findById(7L)).thenReturn(Optional.of(connection));
        when(connectionRepository.saveAndFlush(any(CareConnection.class))).thenAnswer(returnsFirstArg());

        service.remove(ravi, 7L);

        assertThat(connection.getStatus()).isEqualTo(ConnectionStatus.REMOVED);
    }

    @Test
    void remove_byAStranger_isNotFound_andChangesNothing() {
        when(connectionRepository.findById(7L)).thenReturn(Optional.of(acceptedWithRavi()));
        User stranger = User.builder().id(99L).name("Mallory").email("m@test.com").build();

        assertThatThrownBy(() -> service.remove(stranger, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Connection not found");
        verify(connectionRepository, never()).saveAndFlush(any());
        verifyNoInteractions(requestRepository);
    }

    @Test
    void remove_connectionThatIsNotActive_isRejected() {
        CareConnection pending = acceptedWithRavi();
        pending.setStatus(ConnectionStatus.PENDING);
        when(connectionRepository.findById(7L)).thenReturn(Optional.of(pending));

        assertThatThrownBy(() -> service.remove(asha, 7L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Only an active connection can be removed");
    }

    @Test
    void caringFor_listsTheUsersThisCaregiverLooksAfter() {
        when(connectionRepository.findByCaregiverIdAndStatus(2L, ConnectionStatus.ACCEPTED))
                .thenReturn(List.of(acceptedWithRavi()));

        List<CaringForResponse> result = service.getCaringFor(ravi);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserName()).isEqualTo("Asha");
    }
}