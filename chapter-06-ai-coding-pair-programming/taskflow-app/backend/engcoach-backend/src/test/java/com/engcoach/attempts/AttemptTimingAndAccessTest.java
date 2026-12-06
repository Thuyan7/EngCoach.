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
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, attempt timing and access. Risks from docs/test-strategy.md:
 * K1 (an attempt is lost or unusable when the time runs out): tests N1, E2, E14.
 * K6 (one user reads another user's data): test E1.
 *
 * Expected results come from feature-specification.md section 5 and 6 (decisions recorded 2026-12-05),
 * openapi.yaml, and software-architecture.md section 5. The clock is controlled by writing attempts.started_at
 * in the past, so no test sleeps. No ANTHROPIC_API_KEY is set under src/test, so no explanation call leaves
 * the machine.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttemptTimingAndAccessTest {

    private static final int MOCK_TEST_LIMIT_SECONDS = 7200; // openapi.yaml: POST /attempts, MOCK_TEST is 2 hours

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ToeicTestRepository toeicTestRepository;
    @Autowired private TestPartRepository testPartRepository;
    @Autowired private TestQuestionRepository testQuestionRepository;
    @Autowired private QuestionGroupRepository questionGroupRepository;

    @BeforeEach
    void clearFixtures() {
        testQuestionRepository.deleteAll();
        testPartRepository.deleteAll();
        toeicTestRepository.deleteAll();
        questionGroupRepository.deleteAll();
        questionRepository.deleteAll();
    }

    // ---- fixtures -------------------------------------------------------------------------------------------

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    // Every question has the correct option "A", so a test chooses right or wrong by sending "A" or "B".
    private Long question(String part) {
        return questionRepository.save(new Question(part, "Prompt text.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
    }

    // The published Test that a MOCK_TEST attempt runs on, holding exactly the given Part 5 questions.
    private void publishMockTest(Long... questionIds) {
        ToeicTest test = toeicTestRepository.save(new ToeicTest("Mock Test", "Fixture", true));
        testPartRepository.save(new TestPart(test.getId(), "Part 5", questionIds.length, MOCK_TEST_LIMIT_SECONDS, 5));
        int order = 1;
        for (Long questionId : questionIds) {
            testQuestionRepository.save(new TestQuestion(test.getId(), questionId, null, order));
            order++;
        }
    }

    // A published Test with one Part 5 question (600 seconds) and one Part 7 question (1200 seconds).
    private Long publishTestWithTwoParts(Long part5Question, Long part7Question) {
        ToeicTest test = toeicTestRepository.save(new ToeicTest("Two Part Test", "Fixture", true));
        testPartRepository.save(new TestPart(test.getId(), "Part 5", 1, 600, 5));
        testPartRepository.save(new TestPart(test.getId(), "Part 7", 1, 1200, 7));
        testQuestionRepository.save(new TestQuestion(test.getId(), part5Question, null, 1));
        testQuestionRepository.save(new TestQuestion(test.getId(), part7Question, null, 2));
        return test.getId();
    }

    private long startAttempt(String token, Map<String, Object> body) throws Exception {
        String response = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    private void saveAnswerOk(String token, long attemptId, Long questionId, String option) throws Exception {
        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + questionId)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", option))))
                .andExpect(status().isOk());
    }

    // Moves the start of an attempt into the past: the clock is controlled through data, nothing sleeps.
    private void startedSecondsAgo(long attemptId, long secondsAgo) {
        jdbcTemplate.update("UPDATE attempts SET started_at = ? WHERE id = ?",
                Timestamp.from(Instant.now().minusSeconds(secondsAgo)), attemptId);
    }

    // ---- N1 (K1): submit after the deadline ----------------------------------------------------------------

    // Spec 5 and PRD OQ-003 (decision 2026-12-05): after the deadline a late answer is rejected, but a submit
    // is still accepted and grades the answers that were already saved. Unanswered questions count as incorrect.
    @Test
    void submit_afterTheDeadline_stillGradesTheAnswersAlreadySaved() throws Exception {
        String token = registerAndGetToken("p83-n1-late-submit@example.com");
        Long answered = question("Part 5");
        Long unanswered = question("Part 5");
        publishMockTest(answered, unanswered);
        long attemptId = startAttempt(token, Map.of("type", "MOCK_TEST"));
        saveAnswerOk(token, attemptId, answered, "A");
        startedSecondsAgo(attemptId, MOCK_TEST_LIMIT_SECONDS + 60);

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + unanswered)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", "A"))))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.score").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(2));

        mockMvc.perform(get("/attempts/" + attemptId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.answers.length()").value(1));
    }

    // ---- E2 (K1, K12): remaining time follows real elapsed time ---------------------------------------------

    // Spec 5 Recovery: "closing/reopening restores exact progress and remaining time; timer keeps running against
    // real elapsed time". Reopening is starting the same mock test again, which resumes the same attempt.
    @Test
    void resume_afterThirtyMinutes_restoresRemainingTimeFromRealElapsedTime() throws Exception {
        String token = registerAndGetToken("p83-e2-resume-time@example.com");
        publishMockTest(question("Part 5"));
        long attemptId = startAttempt(token, Map.of("type", "MOCK_TEST"));
        startedSecondsAgo(attemptId, 1800);

        long resumedId = startAttempt(token, Map.of("type", "MOCK_TEST"));
        assertEquals(attemptId, resumedId, "starting the same mock test again must resume the open attempt");

        String body = mockMvc.perform(get("/attempts/" + resumedId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long remaining = objectMapper.readTree(body).get("remainingSeconds").asLong();
        long expected = MOCK_TEST_LIMIT_SECONDS - 1800;
        // 1800 seconds had passed when the attempt was written; allow a few seconds for the test itself to run.
        assertTrue(remaining <= expected && remaining >= expected - 20,
                "remainingSeconds should be about " + expected + " but was " + remaining);
    }

    // ---- E14 (K1): a selected-Parts Test attempt is timed too ------------------------------------------------

    // openapi.yaml: PUT answers returns 409 when the time limit has expired, and POST /attempts says a TEST attempt
    // takes its time limit from the durations of the chosen Parts (here Part 5 only: 600 seconds).
    @Test
    void saveAnswer_afterSelectedPartsTestExpires_returns409AndKeepsTheEarlierAnswer() throws Exception {
        String token = registerAndGetToken("p83-e14-test-expiry@example.com");
        Long part5 = question("Part 5");
        Long part7 = question("Part 7");
        Long testId = publishTestWithTwoParts(part5, part7);
        long attemptId = startAttempt(token, Map.of("type", "TEST", "testId", testId, "parts", List.of("Part 5")));
        saveAnswerOk(token, attemptId, part5, "A");
        startedSecondsAgo(attemptId, 600 + 1);

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + part5)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", "B"))))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").exists());

        mockMvc.perform(get("/attempts/" + attemptId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingSeconds").value(0))
                .andExpect(jsonPath("$.answers.length()").value(1))
                .andExpect(jsonPath("$.answers[0].chosenOption").value("A"));
    }

    // ---- E1 (K6): another user's score ----------------------------------------------------------------------

    // software-architecture.md section 5: "Accessing another user's attempt: 403, never 404"; openapi.yaml lists 403
    // for GET /attempts/{id}/score; spec 6 Authorization. The owner's own call is the control: it proves the 403
    // below comes from ownership, not from a broken fixture.
    @Test
    void score_ofAnotherUsersAttempt_returns403AndNoScoreData() throws Exception {
        String owner = registerAndGetToken("p83-e1-owner@example.com");
        String other = registerAndGetToken("p83-e1-other@example.com");
        Long questionId = question("Part 5");
        publishMockTest(questionId);
        long attemptId = startAttempt(owner, Map.of("type", "MOCK_TEST"));
        saveAnswerOk(owner, attemptId, questionId, "A");
        mockMvc.perform(post("/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk());

        mockMvc.perform(get("/attempts/" + attemptId + "/score").header("Authorization", "Bearer " + owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parts").isArray());

        mockMvc.perform(get("/attempts/" + attemptId + "/score").header("Authorization", "Bearer " + other))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.type").exists())
                .andExpect(jsonPath("$.title").exists())
                .andExpect(jsonPath("$.detail").exists())
                .andExpect(jsonPath("$.instance").exists())
                .andExpect(jsonPath("$.parts").doesNotExist())
                .andExpect(jsonPath("$.estimate").doesNotExist());
    }
}
