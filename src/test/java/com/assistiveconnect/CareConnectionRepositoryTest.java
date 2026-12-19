package com.assistiveconnect;

import com.assistiveconnect.entity.CareConnection;
import com.assistiveconnect.entity.ConnectionStatus;
import com.assistiveconnect.entity.Role;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.CareConnectionRepository;
import com.assistiveconnect.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class CareConnectionRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CareConnectionRepository connectionRepository;

    private User newUser() {
        return userRepository.save(User.builder()
                .name("Test User")
                .email("user-" + UUID.randomUUID() + "@test.com")
                .password("not-a-real-hash")
                .role(Role.USER)
                .emailVerified(true)
                .build());
    }

    private String newEmail() {
        return "caregiver-" + UUID.randomUUID() + "@test.com";
    }

    private CareConnection invite(User user, String email) {
        return CareConnection.builder()
                .user(user)
                .inviteeEmail(email)
                .expiresAt(Instant.now().plus(Duration.ofDays(7)))
                .build();
    }

    @Test
    void samePairTwice_isRejected() {
        User asha = newUser();
        String ravi = newEmail();
        connectionRepository.saveAndFlush(invite(asha, ravi));

        assertThatThrownBy(() -> connectionRepository.saveAndFlush(invite(asha, ravi)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameEmailInDifferentCase_isTheSamePair() {
        User asha = newUser();
        String ravi = newEmail();
        connectionRepository.saveAndFlush(invite(asha, ravi));

        assertThatThrownBy(() -> connectionRepository.saveAndFlush(invite(asha, ravi.toUpperCase())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void oneUserCanHaveManyCaregivers_andOneCaregiverCanHelpManyUsers() {
        User asha = newUser();
        User john = newUser();
        String ravi = newEmail();
        String meena = newEmail();

        connectionRepository.saveAndFlush(invite(asha, ravi));
        connectionRepository.saveAndFlush(invite(asha, meena));
        connectionRepository.saveAndFlush(invite(john, ravi));

        assertThat(connectionRepository.findByUserIdOrderByCreatedAtDesc(asha.getId())).hasSize(2);
        assertThat(connectionRepository
                .findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(ravi, ConnectionStatus.PENDING))
                .hasSize(2);
    }

    @Test
    void findsPendingInvitations_ignoringCase_andOnlyWhilePending() {
        User asha = newUser();
        String ravi = newEmail();
        CareConnection saved = connectionRepository.saveAndFlush(invite(asha, ravi));

        List<CareConnection> found = connectionRepository
                .findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(ravi.toUpperCase(), ConnectionStatus.PENDING);
        assertThat(found).hasSize(1);

        saved.setStatus(ConnectionStatus.ACCEPTED);
        connectionRepository.saveAndFlush(saved);

        assertThat(connectionRepository
                .findByInviteeEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(ravi, ConnectionStatus.PENDING))
                .isEmpty();
    }
}