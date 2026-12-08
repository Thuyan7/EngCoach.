package com.engcoach.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, registration. Risk K11 (account identity and credentials): test E6, decision ND3 (approved 2026-12-05,
 * change approved 2026-12-08).
 *
 * Reproduced on CI before this change: a password longer than 72 bytes was accepted and then silently cut, so
 * login accepted any text that shared the first 72 bytes. Rule now: a password (or new password) over 72 bytes
 * in UTF-8 is rejected with 422 and a field error, nothing is created or changed, and the limit counts bytes,
 * not characters. Login does not apply the limit, so an account that already has a longer password can still
 * sign in.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PasswordLengthLimitTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private String json(Map<String, String> fields) throws Exception {
        return objectMapper.writeValueAsString(fields);
    }

    private void register(String email, String password, int expectedStatus) throws Exception {
        mockMvc.perform(post("/auth/register").contentType("application/json")
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().is(expectedStatus));
    }

    @Test
    void register_withExactly72Bytes_isAccepted() throws Exception {
        register("limit-72@example.com", "a".repeat(72), 201);
    }

    @Test
    void register_with73Bytes_returns422WithAFieldError_andCreatesNoUser() throws Exception {
        mockMvc.perform(post("/auth/register").contentType("application/json")
                        .content(json(Map.of("email", "limit-73@example.com", "password", "a".repeat(73)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").exists())
                .andExpect(jsonPath("$.fieldErrors.password").exists());

        assertTrue(userRepository.findByEmailIgnoreCase("limit-73@example.com").isEmpty(), "no user may be created");
    }

    @Test
    void register_limitCountsBytesNotCharacters() throws Exception {
        register("limit-accent-ok@example.com", "é".repeat(36), 201);  // 36 characters, 72 bytes
        register("limit-accent-bad@example.com", "é".repeat(37), 422); // 37 characters, 74 bytes
    }

    @Test
    void resetPassword_withANewPasswordOver72Bytes_returns422WithAFieldError() throws Exception {
        mockMvc.perform(post("/auth/reset-password").contentType("application/json")
                        .content(json(Map.of("token", "any-token", "newPassword", "a".repeat(73)))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.fieldErrors.newPassword").exists());
    }

    @Test
    void resetPassword_withANewPasswordOfExactly72Bytes_passesValidation() throws Exception {
        // The token is unknown, so the request is refused for that reason (410), not for the password.
        mockMvc.perform(post("/auth/reset-password").contentType("application/json")
                        .content(json(Map.of("token", "never-issued", "newPassword", "a".repeat(72)))))
                .andExpect(status().isGone());
    }

    @Test
    void login_withAPasswordOver72Bytes_isNotRejectedByTheLimit_andAnAccountCreatedBeforeTheRuleCanStillSignIn()
            throws Exception {
        String longPassword = "p".repeat(100);
        userRepository.save(new User("limit-legacy@example.com", passwordEncoder.encode(longPassword)));

        mockMvc.perform(post("/auth/login").contentType("application/json")
                        .content(json(Map.of("email", "limit-legacy@example.com", "password", longPassword))))
                .andExpect(status().isOk());

        // An unknown account with a long password gets the ordinary 401, not a 422 about the length.
        mockMvc.perform(post("/auth/login").contentType("application/json")
                        .content(json(Map.of("email", "limit-nobody@example.com", "password", longPassword))))
                .andExpect(status().isUnauthorized());
    }
}
