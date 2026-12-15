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

    // ---------- helpers ----------

    private String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@test.com";
    }

    // Registers a new user and returns their JWT token
    private String registerAndGetToken(String email) throws Exception {
        String body = """
                {"name":"Test User","email":"%s","password":"password123","phone":"9999999999"}
                """.formatted(email);
        String response = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("token").asText();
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
        String body = """
                {"name":"Sneaky","email":"%s","password":"password123","role":"ADMIN"}
                """.formatted(uniqueEmail());
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is2xxSuccessful())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void registration_withDuplicateVerifiedEmail_isRejected() throws Exception {
        String email = uniqueEmail();
        registerAndGetToken(email);
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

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
        String intruderToken = registerAndGetToken(email);   // never verified

        String ownerToken = registerAndGetToken(email);      // the real owner

        mockMvc.perform(get("/api/requests").header("Authorization", bearer(intruderToken)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/requests").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk());
    }

    @Test
    void replacedAccount_doesNotKeepTheOldData() throws Exception {
        String email = uniqueEmail();
        String intruderToken = registerAndGetToken(email);
        mockMvc.perform(post("/api/contacts")
                        .header("Authorization", bearer(intruderToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Fake\",\"phone\":\"1111111111\"}"))
                .andExpect(status().isCreated());

        String ownerToken = registerAndGetToken(email);

        mockMvc.perform(get("/api/contacts").header("Authorization", bearer(ownerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
    @Test
    void me_showsThatNewAccountIsNotVerified() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(get("/api/users/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.emailVerified").value(false));
    }

    @Test
    void resendVerification_rightAfterRegistration_isRateLimited() throws Exception {
        String token = registerAndGetToken(uniqueEmail());
        mockMvc.perform(post("/api/users/me/resend-verification").header("Authorization", bearer(token)))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void resendVerification_whenAlreadyVerified_isRejected() throws Exception {
        String email = uniqueEmail();
        String token = registerAndGetToken(email);
        User user = userRepository.findByEmail(email).orElseThrow();
        user.setEmailVerified(true);
        userRepository.save(user);

        mockMvc.perform(post("/api/users/me/resend-verification").header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest());
    }
}