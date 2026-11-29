package com.engcoach.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding L4: logging in with an unknown email must cost the same as a
 * wrong password, so response time does not reveal which emails are registered.
 * Wall-clock time is too noisy to assert on, so the test checks the cause: the
 * password hash comparison must run even when the email is unknown.
 */
@SpringBootTest
@AutoConfigureMockMvc
class LoginTimingTest {

    @Autowired private MockMvc mockMvc;
    @SpyBean private PasswordEncoder passwordEncoder;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private String login(String email, String password, int expectedStatus) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", password));
        return mockMvc.perform(post("/auth/login").contentType("application/json").content(body))
                .andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
    }

    @Test
    void loginWithUnknownEmail_stillRunsAPasswordComparison() throws Exception {
        login("l4-nobody@example.com", "unknown-user-password", 401);

        verify(passwordEncoder, times(1)).matches(eq("unknown-user-password"), anyString());
    }

    // Invariant: unknown email and wrong password stay indistinguishable.
    @Test
    void unknownEmailAndWrongPassword_returnTheSameError() throws Exception {
        String registerBody = objectMapper.writeValueAsString(
                Map.of("email", "l4-known@example.com", "password", "correct-horse-battery"));
        mockMvc.perform(post("/auth/register").contentType("application/json").content(registerBody));

        String unknownEmail = login("l4-missing@example.com", "wrong-password-1", 401);
        String wrongPassword = login("l4-known@example.com", "wrong-password-1", 401);

        assertEquals(objectMapper.readTree(wrongPassword).get("type"), objectMapper.readTree(unknownEmail).get("type"));
        assertEquals(objectMapper.readTree(wrongPassword).get("title"), objectMapper.readTree(unknownEmail).get("title"));
        assertEquals(objectMapper.readTree(wrongPassword).get("detail"), objectMapper.readTree(unknownEmail).get("detail"));
    }
}
