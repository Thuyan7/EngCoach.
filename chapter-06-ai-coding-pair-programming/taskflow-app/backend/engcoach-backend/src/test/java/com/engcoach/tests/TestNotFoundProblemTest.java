package com.engcoach.tests;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding D2: a Test that does not exist (or is not published) must be
 * reported as "Test not found", not as "Attempt not found".
 */
@SpringBootTest
@AutoConfigureMockMvc
class TestNotFoundProblemTest {

    private static final String BASE = "https://engcoach.app/problems/";

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private String token(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    @Test
    void getUnknownTest_returns404TestNotFoundProblem() throws Exception {
        mockMvc.perform(get("/tests/999999").header("Authorization", "Bearer " + token("d2-get@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(BASE + "test-not-found"))
                .andExpect(jsonPath("$.title").value("Test not found"));
    }

    @Test
    void startAttemptOnUnknownTest_returns404TestNotFoundProblem() throws Exception {
        String body = objectMapper.writeValueAsString(
                Map.of("type", "TEST", "testId", 999999, "parts", List.of("Part 5")));

        mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token("d2-start@example.com"))
                        .contentType("application/json").content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(BASE + "test-not-found"));
    }

    // Invariant: an unknown attempt id is still reported as "Attempt not found".
    @Test
    void getUnknownAttempt_stillReturns404AttemptNotFoundProblem() throws Exception {
        mockMvc.perform(get("/attempts/999999").header("Authorization", "Bearer " + token("d2-attempt@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(BASE + "attempt-not-found"));
    }
}
