package com.assistiveconnect.service;

import com.assistiveconnect.dto.EmergencyEventResponse;
import com.assistiveconnect.dto.SosRequest;
import com.assistiveconnect.entity.EmergencyContact;
import com.assistiveconnect.entity.EmergencyEvent;
import com.assistiveconnect.entity.NotificationType;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.EmergencyContactRepository;
import com.assistiveconnect.repository.EmergencyEventRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmergencyServiceTest {

    @Mock
    private EmergencyEventRepository eventRepository;
    @Mock
    private EmergencyContactRepository contactRepository;
    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private EmergencyService service;

    private final User asha = User.builder().id(1L).name("Asha").email("asha@test.com").build();

    private EmergencyContact contact(String name) {
        return EmergencyContact.builder().name(name).phone("9999999999").build();
    }

    @Test
    void sos_withNoContacts_reportsZero_andSendsNothing() {
        when(eventRepository.save(any(EmergencyEvent.class))).thenAnswer(returnsFirstArg());
        when(contactRepository.findByUserId(1L)).thenReturn(List.of());

        EmergencyEventResponse response = service.triggerSos(asha, new SosRequest());

        assertThat(response.getAlertedCount()).isEqualTo(0);
        verifyNoInteractions(notificationService);
    }

    @Test
    void sos_withTwoContacts_reportsTwo_andAlertsBoth() {
        when(eventRepository.save(any(EmergencyEvent.class))).thenAnswer(returnsFirstArg());
        when(contactRepository.findByUserId(1L)).thenReturn(List.of(contact("Ravi"), contact("Meena")));

        EmergencyEventResponse response = service.triggerSos(asha, new SosRequest());

        assertThat(response.getAlertedCount()).isEqualTo(2);
        verify(notificationService, times(2))
                .send(eq(asha), eq(NotificationType.SOS_ALERT), any(), any(), any());
    }
}