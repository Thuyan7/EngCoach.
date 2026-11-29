package com.engcoach.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding R5: two concurrent registrations of the same email both pass
 * the "already registered?" check, and the loser hits the database unique
 * constraint. That loser must get the same "email already registered" problem
 * as an ordinary duplicate. The race is simulated deterministically by making
 * the check wrongly report "not registered".
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthRegistrationRaceTest {

    private static final String EMAIL = "r5-race@example.com";
    private static final String EMAIL_TAKEN_TYPE = "https://engcoach.app/problems/email-already-registered";

    @Autowired
    private MockMvc mockMvc;

    @SpyBean
    private UserRepository userRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private String registerBody() throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", EMAIL, "password", "correct-horse-battery"));
    }

    @Test
    void registerLosingTheRace_returnsTheEmailAlreadyRegisteredProblem() throws Exception {
        mockMvc.perform(post("/auth/register").contentType("application/json").content(registerBody()))
                .andExpect(status().is2xxSuccessful());

        // The winner's row is not visible to the loser's check yet.
        doReturn(false).when(userRepository).existsByEmailIgnoreCase(EMAIL);

        mockMvc.perform(post("/auth/register").contentType("application/json").content(registerBody()))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.type").value(EMAIL_TAKEN_TYPE))
                .andExpect(jsonPath("$.title").value("Email already registered"));

        long rows = userRepository.findAll().stream().filter(u -> EMAIL.equalsIgnoreCase(u.getEmail())).count();
        assertEquals(1, rows, "the loser must not create a second user");
    }

    // Invariant: the ordinary duplicate path is unchanged.
    @Test
    void ordinaryDuplicateRegistration_stillReturnsTheSameProblem() throws Exception {
        String email = "r5-plain@example.com";
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().is2xxSuccessful());

        mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value(EMAIL_TAKEN_TYPE));
    }
}
