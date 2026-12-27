package com.assistiveconnect;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;
import com.assistiveconnect.entity.User;
import com.assistiveconnect.repository.UserRepository;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import com.assistiveconnect.entity.Role;
import static org.assertj.core.api.Assertions.assertThat;
import com.assistiveconnect.entity.TokenPurpose;
import com.assistiveconnect.repository.AccountTokenRepository;
import java.util.List;
import com.assistiveconnect.entity.AccountToken;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.test.web.servlet.ResultActions;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountTokenRepository tokenRepository;

    // ---------- helpers ----------

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }

    private void register(String email) throws Exception {
        String body = """
            {"name":"Test User","email":"%s","password":"password123","phone":"9999999999"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    private void markVerified(String email) {
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);
    }

    private String login(String email) throws Exception {
        String body = """
            {"email":"%s","password":"password123"}
            """.formatted(email);
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
    }
    private void saveResetToken(String email, String rawToken, Instant expiresAt) throws Exception {
        User user = userRepository.findByEmail(email).orElseThrow();
        String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        tokenRepository.save(AccountToken.builder()
                .user(user).tokenHash(hash).purpose(TokenPurpose.PASSWORD_RESET)
                .expiresAt(expiresAt).build());
    }

    private String resetBody(String token, String newPassword) {
        return "{\"token\":\"" + token + "\",\"newPassword\":\"" + newPassword + "\"}";
    }
    private ResultActions loginAttempt(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}"));
    }
    private long addContact(String token, String contactJson) throws Exception {
        String response = mockMvc.perform(post("/api/contacts")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(contactJson))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions invite(String token, long contactId) throws Exception {
        return mockMvc.perform(post("/api/connections/invite")
                .header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"contactId\":" + contactId + "}"));
    }
    private long firstConnectionId(String userToken) throws Exception {
        String list = mockMvc.perform(get("/api/connections").header("Authorization", bearer(userToken)))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(list).get(0).get("id").asLong();
    }

    // A signed-in caregiver. Registration always creates a USER, so promote first, then sign in
    private String registerCaregiverAndGetToken(String email) throws Exception {
        register(email);
        markVerified(email);
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setRole(Role.CAREGIVER);
        userRepository.save(user);
        return login(email);
    }

    private long createRequest(String token, String description) throws Exception {
        String response = mockMvc.perform(post("/api/requests")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"Mobility\",\"description\":\"" + description + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    // The user invites the caregiver's email and the caregiver accepts
    private void connect(String userToken, String caregiverEmail, String caregiverToken) throws Exception {
        long contactId = addContact(userToken,
                "{\"name\":\"Ravi\",\"phone\":\"9999999999\",\"email\":\"" + caregiverEmail + "\"}");
        invite(userToken, contactId).andExpect(status().isCreated());
        String list = mockMvc.perform(get("/api/connections/invitations").header("Authorization", bearer(caregiverToken)))
                .andReturn().getResponse().getContentAsString();
        long connectionId = objectMapper.readTree(list).get(0).get("id").asLong();
        mockMvc.perform(post("/api/connections/" + connectionId + "/accept").header("Authorization", bearer(caregiverToken)))
                .andExpect(status().isOk());
    }

    // What the verification link does, then a normal sign-in
    private String registerAndGetToken(String email) throws Exception {
        register(email);
        markVerified(email);
        return login(email);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    // ---------- authentication ----------

    @Test
    void protectedEndpoint_withoutToken_isForbidden() throws Exception {
        mockMvc.perform(get("/api/requests"))
                .andExpect(status().isForbidden());
    }

    @Test
    void protectedEndpoint_withGarbageToken_returns401() throws Exception {
        mockMvc.perform(get("/api/requests").header("Authorization", "Bearer not-a-real-token"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void protectedEndpoint_withValidToken_isAllowed() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(get("/api/requests").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    // ---------- registration rules ----------

    @Test
    void registration_alwaysCreatesNormalUser_evenIfAdminIsRequested() throws Exception {
        String email = uniqueEmail();
        String body = """
            {"name":"Sneaky","email":"%s","password":"password123","role":"ADMIN"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        assertThat(userRepository.findByEmail(email).orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void registration_withDuplicateVerifiedEmail_isRejected() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);     // verified

        String body = """
            {"name":"Again","email":"%s","password":"password123"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void registration_withShortPassword_isRejected() throws Exception {
        String body = """
                {"name":"Shorty","email":"%s","password":"123"}
                """.formatted(uniqueEmail());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    // ---------- role-based access ----------

    @Test
    void normalUser_cannotUseCaregiverEndpoints() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(get("/api/caregiver/requests/pending").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    @Test
    void normalUser_cannotUseAdminEndpoints() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(get("/api/admin/users").header("Authorization", bearer(token)))
                .andExpect(status().isForbidden());
    }

    // ---------- data ownership ----------

    @Test
    void user_cannotCancelAnotherUsersRequest() throws Exception {
        String tokenA = registerAndGetToken(uniqueEmail());
        String tokenB = registerAndGetToken(uniqueEmail());

        // A creates a request
        String created = mockMvc.perform(post("/api/requests")
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"Medical\",\"description\":\"Need help\"}"))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        JsonNode json = objectMapper.readTree(created);
        long requestId = json.get("id").asLong();

        // B tries to cancel it: the query is scoped to B, so it is "not found"
        mockMvc.perform(patch("/api/requests/" + requestId + "/cancel")
                        .header("Authorization", bearer(tokenB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request not found"));

        // A's request is untouched
        mockMvc.perform(get("/api/requests").header("Authorization", bearer(tokenA)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    void user_doesNotSeeAnotherUsersRequests() throws Exception {
        String tokenA = registerAndGetToken(uniqueEmail());
        String tokenB = registerAndGetToken(uniqueEmail());

        mockMvc.perform(post("/api/requests")
                        .header("Authorization", bearer(tokenA))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"category\":\"Shopping\",\"description\":\"Groceries\"}"))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(get("/api/requests").header("Authorization", bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }


    @Test
    void registration_withUnverifiedEmail_replacesTheOldAccount() throws Exception {
        String email = uniqueEmail();
        register(email);          // someone who never verified
        register(email);          // the real owner takes the email over
        markVerified(email);
        String token = login(email);

        mockMvc.perform(get("/api/requests").header("Authorization", bearer(token)))
                .andExpect(status().isOk());
    }

    @Test
    void registration_doesNotReturnAToken() throws Exception {
        String body = """
            {"name":"Test User","email":"%s","password":"password123"}
            """.formatted(uniqueEmail());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void login_withUnverifiedEmail_isForbidden() throws Exception {
        String email = uniqueEmail();
        register(email);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));
    }

    @Test
    void login_withWrongPassword_isUnauthorized_evenIfUnverified() throws Exception {
        String email = uniqueEmail();
        register(email);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resendVerification_givesTheSameAnswerForAnyEmail() throws Exception {
        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueEmail() + "\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void forgotPassword_answersTheSameWhetherOrNotTheEmailExists() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);   // a verified account

        String known = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String unknown = mockMvc.perform(post("/api/auth/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + uniqueEmail() + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(known).isEqualTo(unknown);
    }

    @Test
    void forgotPassword_createsAResetTokenOnlyForVerifiedAccounts() throws Exception {
        String verified = uniqueEmail();
        registerAndGetToken(verified);
        String unverified = uniqueEmail();
        register(unverified);

        for (String email : List.of(verified, unverified)) {
            mockMvc.perform(post("/api/auth/forgot-password")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"" + email + "\"}"))
                    .andExpect(status().isOk());
        }

        Long verifiedId = userRepository.findByEmail(verified).orElseThrow().getId();
        Long unverifiedId = userRepository.findByEmail(unverified).orElseThrow().getId();
        assertThat(tokenRepository.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(
                verifiedId, TokenPurpose.PASSWORD_RESET)).isPresent();
        assertThat(tokenRepository.findFirstByUserIdAndPurposeOrderByCreatedAtDesc(
                unverifiedId, TokenPurpose.PASSWORD_RESET)).isEmpty();
    }
    @Test
    void resetPassword_withValidLink_changesPasswordAndSignsOutOldSessions() throws Exception {
        String email = uniqueEmail();
        String oldSession = registerAndGetToken(email);
        saveResetToken(email, "reset-token-1", Instant.now().plusSeconds(3600));
        Thread.sleep(1100);   // sessions are timed to the second

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-1", "newPassword456")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/requests").header("Authorization", bearer(oldSession)))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"newPassword456\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void resetPassword_linkWorksOnlyOnce() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);
        saveResetToken(email, "reset-token-2", Instant.now().plusSeconds(3600));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-2", "newPassword456")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-2", "anotherPassword789")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resetPassword_withExpiredLink_isRejected() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);
        saveResetToken(email, "reset-token-3", Instant.now().minusSeconds(60));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-3", "newPassword456")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void resetPassword_withShortPassword_isRejected() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);
        saveResetToken(email, "reset-token-4", Instant.now().plusSeconds(3600));

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-4", "short")))
                .andExpect(status().isBadRequest());
    }
    @Test
    void login_isBlockedAfterFiveWrongPasswords() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);

        for (int i = 0; i < 5; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }
        // even the right password is refused while locked
        loginAttempt(email, "password123")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void passwordReset_liftsTheLoginLockout() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);
        for (int i = 0; i < 5; i++) {
            loginAttempt(email, "wrong-password").andExpect(status().isUnauthorized());
        }

        saveResetToken(email, "reset-token-5", Instant.now().plusSeconds(3600));
        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(resetBody("reset-token-5", "newPassword456")))
                .andExpect(status().isOk());

        loginAttempt(email, "newPassword456").andExpect(status().isOk());
    }
    @Test
    void invitingAContact_createsOneInvitation_andARepeatIsRefused() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        long contactId = addContact(token,
                "{\"name\":\"Ravi\",\"phone\":\"9999999999\",\"email\":\"" + uniqueEmail() + "\"}");

        invite(token, contactId)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"));
        invite(token, contactId).andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/connections").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invitingAContactWithoutEmail_isRefused() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        long contactId = addContact(token, "{\"name\":\"Meena\",\"phone\":\"9999999999\"}");

        invite(token, contactId).andExpect(status().isBadRequest());
    }

    @Test
    void cannotInviteUsingAnotherUsersContact() throws Exception {
        String tokenA = registerAndGetToken(uniqueEmail());
        String tokenB = registerAndGetToken(uniqueEmail());
        long contactOfA = addContact(tokenA,
                "{\"name\":\"Ravi\",\"phone\":\"9999999999\",\"email\":\"" + uniqueEmail() + "\"}");

        invite(tokenB, contactOfA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Emergency contact not found"));
    }

    @Test
    void caregiver_seesAndAcceptsOnlyRequestsFromConnectedUsers() throws Exception {
        String ashaToken = registerAndGetToken(uniqueEmail());
        String strangerToken = registerAndGetToken(uniqueEmail());
        String raviEmail = uniqueEmail();
        String raviToken = registerCaregiverAndGetToken(raviEmail);
        connect(ashaToken, raviEmail, raviToken);

        long ashaRequest = createRequest(ashaToken, "Asha needs help");
        createRequest(strangerToken, "Stranger needs help");

        mockMvc.perform(get("/api/caregiver/requests/pending").header("Authorization", bearer(raviToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].description").value("Asha needs help"));

        mockMvc.perform(post("/api/caregiver/requests/" + ashaRequest + "/accept")
                        .header("Authorization", bearer(raviToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNED"));
    }

    @Test
    void caregiver_cannotAcceptRequestFromUnconnectedUser() throws Exception {
        String strangerToken = registerAndGetToken(uniqueEmail());
        String raviToken = registerCaregiverAndGetToken(uniqueEmail());
        long requestId = createRequest(strangerToken, "Stranger needs help");

        mockMvc.perform(post("/api/caregiver/requests/" + requestId + "/accept")
                        .header("Authorization", bearer(raviToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Request not found"));
    }
    private int acceptStatus(String caregiverToken, long requestId) throws Exception {
        return mockMvc.perform(post("/api/caregiver/requests/" + requestId + "/accept")
                        .header("Authorization", bearer(caregiverToken)))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void twoCaregiversAcceptingTheSameRequest_onlyOneWins() throws Exception {
        String ashaToken = registerAndGetToken(uniqueEmail());
        String email1 = uniqueEmail();
        String email2 = uniqueEmail();
        String token1 = registerCaregiverAndGetToken(email1);
        String token2 = registerCaregiverAndGetToken(email2);
        connect(ashaToken, email1, token1);
        connect(ashaToken, email2, token2);
        long requestId = createRequest(ashaToken, "Needs help right now");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> first = () -> { start.await(); return acceptStatus(token1, requestId); };
        Callable<Integer> second = () -> { start.await(); return acceptStatus(token2, requestId); };
        Future<Integer> f1 = pool.submit(first);
        Future<Integer> f2 = pool.submit(second);
        start.countDown();                       // both go at the same moment
        List<Integer> codes = List.of(f1.get(15, TimeUnit.SECONDS), f2.get(15, TimeUnit.SECONDS));
        pool.shutdown();

        assertThat(codes).containsExactlyInAnyOrder(200, 400);
    }
    @Test
    void removingACaregiver_endsAccess_andReturnsUnfinishedRequestsToPending() throws Exception {
        String ashaToken = registerAndGetToken(uniqueEmail());
        String raviEmail = uniqueEmail();
        String raviToken = registerCaregiverAndGetToken(raviEmail);
        connect(ashaToken, raviEmail, raviToken);
        long requestId = createRequest(ashaToken, "Needs help");
        mockMvc.perform(post("/api/caregiver/requests/" + requestId + "/accept")
                        .header("Authorization", bearer(raviToken)))
                .andExpect(status().isOk());
        long connectionId = firstConnectionId(ashaToken);

        mockMvc.perform(post("/api/connections/" + connectionId + "/remove")
                        .header("Authorization", bearer(ashaToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));

        // Ravi no longer has the request, cannot read Asha's details, and does not see her queue
        mockMvc.perform(get("/api/caregiver/requests").header("Authorization", bearer(raviToken)))
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/caregiver/requests/" + requestId + "/requester")
                        .header("Authorization", bearer(raviToken)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/caregiver/requests/pending").header("Authorization", bearer(raviToken)))
                .andExpect(jsonPath("$.length()").value(0));

        // Asha's request is waiting again
        mockMvc.perform(get("/api/requests").header("Authorization", bearer(ashaToken)))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].caregiverId").isEmpty());
    }

    @Test
    void caregiverCanLeave() throws Exception {
        String ashaToken = registerAndGetToken(uniqueEmail());
        String raviEmail = uniqueEmail();
        String raviToken = registerCaregiverAndGetToken(raviEmail);
        connect(ashaToken, raviEmail, raviToken);

        String list = mockMvc.perform(get("/api/connections/caring-for").header("Authorization", bearer(raviToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andReturn().getResponse().getContentAsString();
        long connectionId = objectMapper.readTree(list).get(0).get("id").asLong();

        mockMvc.perform(post("/api/connections/" + connectionId + "/remove")
                        .header("Authorization", bearer(raviToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REMOVED"));
        mockMvc.perform(get("/api/connections/caring-for").header("Authorization", bearer(raviToken)))
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void strangerCannotRemoveAConnection() throws Exception {
        String ashaToken = registerAndGetToken(uniqueEmail());
        String raviEmail = uniqueEmail();
        String raviToken = registerCaregiverAndGetToken(raviEmail);
        String strangerToken = registerAndGetToken(uniqueEmail());
        connect(ashaToken, raviEmail, raviToken);
        long connectionId = firstConnectionId(ashaToken);

        mockMvc.perform(post("/api/connections/" + connectionId + "/remove")
                        .header("Authorization", bearer(strangerToken)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Connection not found"));
    }

    @Test
    void registration_asCaregiver_createsACaregiverAccount() throws Exception {
        String email = uniqueEmail();
        String body = """
            {"name":"Ravi","email":"%s","password":"password123","accountType":"CAREGIVER"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        assertThat(userRepository.findByEmail(email).orElseThrow().getRole()).isEqualTo(Role.CAREGIVER);
    }

    @Test
    void registration_cannotChooseAdmin() throws Exception {
        String email = uniqueEmail();
        String body = """
            {"name":"Sneaky","email":"%s","password":"password123","accountType":"ADMIN"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.findByEmail(email)).isEmpty();
    }

    @Test
    void registration_unverifiedCaregiverEmail_canBeTakenOver() throws Exception {
        String email = uniqueEmail();
        String body = """
            {"name":"Ravi","email":"%s","password":"password123","accountType":"CAREGIVER"}
            """.formatted(email);
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
    }

    @Test
    void sos_withNoContacts_saysNobodyWasAlerted() throws Exception {
        String token = registerAndGetToken(uniqueEmail());

        mockMvc.perform(post("/api/emergency/sos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertedCount").value(0));
    }

    @Test
    void sos_withTwoContacts_reportsTwo() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        addContact(token, "{\"name\":\"Ravi\",\"phone\":\"9999999999\"}");
        addContact(token, "{\"name\":\"Meena\",\"phone\":\"8888888888\"}");

        mockMvc.perform(post("/api/emergency/sos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.alertedCount").value(2));
    }

    @Test
    void sosHistory_doesNotClaimAnAlertedCount() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(post("/api/emergency/sos")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/emergency/events").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].alertedCount").isEmpty());
    }
}