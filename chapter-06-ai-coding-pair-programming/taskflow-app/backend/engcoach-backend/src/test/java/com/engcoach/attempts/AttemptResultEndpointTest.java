package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding D3: the Result screen needs a read-only way to fetch a graded
 * result (GET /attempts/{id}/result, already named in openapi.yaml), so it no
 * longer has to POST /submit to read one.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttemptResultEndpointTest {

    private static final String BASE = "https://engcoach.app/problems/";

    @Autowired private MockMvc mockMvc;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private AttemptRepository attemptRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seedQuestion() {
        questionRepository.deleteAll();
        questionRepository.save(new Question("Part 5", "Pick one.", "[\"A\",\"B\",\"C\",\"D\"]", "A"));
    }

    private String token(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    /** Starts a Part 5 attempt and answers its question wrongly; returns the attempt id. */
    private long startAnsweredAttempt(String token) throws Exception {
        String started = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("type", "PART_PRACTICE", "part", "Part 5"))))
                .andReturn().getResponse().getContentAsString();
        long attemptId = objectMapper.readTree(started).get("id").asLong();
        long questionId = objectMapper.readTree(mockMvc.perform(get("/attempts/" + attemptId)
                        .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString()).get("questions").get(0).get("id").asLong();
        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + questionId)
                .header("Authorization", "Bearer " + token).contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("chosenOption", "B"))));
        return attemptId;
    }

    @Test
    void result_ofASubmittedAttempt_equalsTheSubmitResponse() throws Exception {
        String token = token("d3-equal@example.com");
        long attemptId = startAnsweredAttempt(token);
        JsonNode submitted = objectMapper.readTree(mockMvc.perform(post("/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        JsonNode result = objectMapper.readTree(mockMvc.perform(get("/attempts/" + attemptId + "/result")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertEquals(submitted, result);
    }

    @Test
    void result_ofAnAttemptThatIsNotSubmitted_returns409AndDoesNotGradeIt() throws Exception {
        String token = token("d3-open@example.com");
        long attemptId = startAnsweredAttempt(token);

        mockMvc.perform(get("/attempts/" + attemptId + "/result").header("Authorization", "Bearer " + token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.type").value(BASE + "attempt-not-submitted"));

        assertEquals(Attempt.STATUS_IN_PROGRESS, attemptRepository.findById(attemptId).orElseThrow().getStatus());
    }

    @Test
    void result_ofAnotherUsersAttempt_returns403() throws Exception {
        String owner = token("d3-owner@example.com");
        long attemptId = startAnsweredAttempt(owner);
        mockMvc.perform(post("/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + owner));

        mockMvc.perform(get("/attempts/" + attemptId + "/result")
                        .header("Authorization", "Bearer " + token("d3-intruder@example.com")))
                .andExpect(status().isForbidden());
    }

    @Test
    void result_ofAnUnknownAttempt_returns404() throws Exception {
        mockMvc.perform(get("/attempts/999999/result")
                        .header("Authorization", "Bearer " + token("d3-unknown@example.com")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value(BASE + "attempt-not-found"));
    }
}
