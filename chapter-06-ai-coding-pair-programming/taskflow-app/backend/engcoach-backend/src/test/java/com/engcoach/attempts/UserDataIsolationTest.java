package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.engcoach.tests.QuestionGroupRepository;
import com.engcoach.tests.TestPart;
import com.engcoach.tests.TestPartRepository;
import com.engcoach.tests.TestQuestion;
import com.engcoach.tests.TestQuestionRepository;
import com.engcoach.tests.ToeicTest;
import com.engcoach.tests.ToeicTestRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, data isolation. Risk K6 (one user sees another user's learning data): test N5.
 *
 * Expected result: feature-specification.md section 6 Authorization, only the owner reads an attempt's data;
 * the progress views (part statistics, mistake list) are built from the caller's own submitted attempts.
 * Existing tests check that a user with no attempts sees nothing. This one gives BOTH users data and checks that
 * each sees only their own, which is the case where a missing user filter would show up.
 *
 * Every fixture question has the correct option "A", so choosing "B" is a wrong answer.
 */
@SpringBootTest
@AutoConfigureMockMvc
class UserDataIsolationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ToeicTestRepository toeicTestRepository;
    @Autowired private TestPartRepository testPartRepository;
    @Autowired private TestQuestionRepository testQuestionRepository;
    @Autowired private QuestionGroupRepository questionGroupRepository;

    private Long testId;
    private Long part5Question;
    private Long part7Question;

    @BeforeEach
    void publishOneTestWithTwoParts() {
        testQuestionRepository.deleteAll();
        testPartRepository.deleteAll();
        toeicTestRepository.deleteAll();
        questionGroupRepository.deleteAll();
        questionRepository.deleteAll();

        part5Question = questionRepository.save(new Question("Part 5", "Part 5 prompt.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
        part7Question = questionRepository.save(new Question("Part 7", "Part 7 prompt.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
        ToeicTest test = toeicTestRepository.save(new ToeicTest("Isolation Test", "Fixture", true));
        testId = test.getId();
        testPartRepository.save(new TestPart(testId, "Part 5", 1, 600, 5));
        testPartRepository.save(new TestPart(testId, "Part 7", 1, 1200, 7));
        testQuestionRepository.save(new TestQuestion(testId, part5Question, null, 1));
        testQuestionRepository.save(new TestQuestion(testId, part7Question, null, 2));
    }

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    // Starts a Test attempt on one Part, answers its single question wrongly, and submits.
    private void submitWrongAnswer(String token, String part, Long questionId) throws Exception {
        String start = objectMapper.writeValueAsString(Map.of("type", "TEST", "testId", testId, "parts", List.of(part)));
        String response = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(start))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long attemptId = objectMapper.readTree(response).get("id").asLong();
        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + questionId)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", "B"))))
                .andExpect(status().isOk());
        mockMvc.perform(post("/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    private JsonNode getJson(String token, String path) throws Exception {
        String body = mockMvc.perform(get(path).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    // Total questions counted across all Parts in a part-stats response, and the names of Parts that counted any.
    private int totalCounted(JsonNode partStats) {
        int total = 0;
        for (JsonNode part : partStats.get("parts")) {
            total += part.get("total").asInt();
        }
        return total;
    }

    private List<String> partsWithData(JsonNode partStats) {
        List<String> names = new java.util.ArrayList<>();
        for (JsonNode part : partStats.get("parts")) {
            if (part.get("total").asInt() > 0) {
                names.add(part.get("part").asText());
            }
        }
        return names;
    }

    @Test
    void mistakes_ofTwoUsersWhoBothHaveData_showOnlyTheCallersOwn() throws Exception {
        String alice = registerAndGetToken("isolation-mistakes-a@example.com");
        String bob = registerAndGetToken("isolation-mistakes-b@example.com");
        String carol = registerAndGetToken("isolation-mistakes-c@example.com");
        submitWrongAnswer(alice, "Part 5", part5Question);
        submitWrongAnswer(bob, "Part 7", part7Question);

        JsonNode aliceMistakes = getJson(alice, "/attempts/mistakes");
        assertEquals(1, aliceMistakes.get("total").asInt());
        assertEquals(1, aliceMistakes.get("mistakes").size());
        assertEquals("Part 5", aliceMistakes.get("mistakes").get(0).get("part").asText());

        JsonNode bobMistakes = getJson(bob, "/attempts/mistakes");
        assertEquals(1, bobMistakes.get("total").asInt());
        assertEquals(1, bobMistakes.get("mistakes").size());
        assertEquals("Part 7", bobMistakes.get("mistakes").get(0).get("part").asText());

        mockMvc.perform(get("/attempts/mistakes").header("Authorization", "Bearer " + carol))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.mistakes.length()").value(0));
    }

    @Test
    void partStats_ofTwoUsersWhoBothHaveData_countOnlyTheCallersOwnAttempts() throws Exception {
        String alice = registerAndGetToken("isolation-stats-a@example.com");
        String bob = registerAndGetToken("isolation-stats-b@example.com");
        String carol = registerAndGetToken("isolation-stats-c@example.com");
        submitWrongAnswer(alice, "Part 5", part5Question);
        submitWrongAnswer(bob, "Part 7", part7Question);

        JsonNode aliceStats = getJson(alice, "/attempts/part-stats");
        assertEquals(1, aliceStats.get("attemptsCounted").asInt());
        assertEquals(1, totalCounted(aliceStats));
        assertEquals(List.of("Part 5"), partsWithData(aliceStats));

        JsonNode bobStats = getJson(bob, "/attempts/part-stats");
        assertEquals(1, bobStats.get("attemptsCounted").asInt());
        assertEquals(1, totalCounted(bobStats));
        assertEquals(List.of("Part 7"), partsWithData(bobStats));

        JsonNode carolStats = getJson(carol, "/attempts/part-stats");
        assertEquals(0, carolStats.get("attemptsCounted").asInt());
        assertEquals(0, totalCounted(carolStats));
    }
}
