package com.engcoach.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Base64;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, registration and login. Risk K11 (account identity): test E5.
 *
 * Expected result: decision ND2, approved 2026-12-05: an email is the same identity whatever its letter case. So
 * registering the same address in another casing is a duplicate (409, no second user), logging in with another
 * casing signs in the same user, and a password reset requested in another casing acts for that user.
 * The behavior already exists (the lookups ignore case); these tests pin it so a change cannot slip in unseen.
 *
 * Not covered here, by decision: surrounding spaces (ND2 says reject, not trim; that is separate behavior).
 */
@SpringBootTest
@AutoConfigureMockMvc
class EmailCaseInsensitivityTest {

    private static final String PASSWORD = "correct-horse-battery";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", PASSWORD));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    // The "sub" claim of a token we just received (the user id), read without verifying it.
    private String subjectOf(String token) throws Exception {
        JsonNode claims = objectMapper.readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
        return claims.get("sub").asText();
    }

    private String loginBody(String email, String password) throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", email, "password", password));
    }

    @Test
    void register_sameEmailInAnotherCasing_returns409ProblemDetail_andCreatesNoSecondUser() throws Exception {
        registerAndGetToken("case-register@example.com");
        long usersBefore = userRepository.count();

        mockMvc.perform(post("/auth/register").contentType("application/json")
                        .content(loginBody("Case-Register@Example.COM", PASSWORD)))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").exists());

        assertEquals(usersBefore, userRepository.count(), "no second user may be created");
    }

    @Test
    void login_withTheEmailInAnotherCasing_signsInTheSameUser_butAWrongPasswordStillFails() throws Exception {
        String registeredToken = registerAndGetToken("case-login@example.com");

        String response = mockMvc.perform(post("/auth/login").contentType("application/json")
                        .content(loginBody("CASE-Login@EXAMPLE.com", PASSWORD)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String loginToken = objectMapper.readTree(response).get("accessToken").asText();
        assertEquals(subjectOf(registeredToken), subjectOf(loginToken), "both tokens must belong to the same user");

        mockMvc.perform(post("/auth/login").contentType("application/json")
                        .content(loginBody("CASE-Login@EXAMPLE.com", "not-the-password-123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void forgotPassword_withTheEmailInAnotherCasing_issuesAResetTokenForTheRegisteredUser() throws Exception {
        registerAndGetToken("case-reset@example.com");
        long tokensBefore = passwordResetTokenRepository.count();

        mockMvc.perform(post("/auth/forgot-password").contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("email", "Case-Reset@Example.com"))))
                .andExpect(status().isOk());

        assertEquals(tokensBefore + 1, passwordResetTokenRepository.count(),
                "a reset token must be created, as for the exact spelling");
    }
}
