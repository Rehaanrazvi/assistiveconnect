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



}