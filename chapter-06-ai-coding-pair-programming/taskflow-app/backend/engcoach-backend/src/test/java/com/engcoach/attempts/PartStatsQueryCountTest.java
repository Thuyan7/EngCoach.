package com.engcoach.attempts;

import com.engcoach.auth.UserRepository;
import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.engcoach.tests.QuestionGroupRepository;
import com.engcoach.tests.TestPartRepository;
import com.engcoach.tests.TestQuestionRepository;
import com.engcoach.tests.ToeicTestRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Follow-up to R9: GET /attempts/part-stats must run a fixed number of SQL statements however many submitted
 * attempts the learner has (it used to run questions and answers queries once per attempt).
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
class PartStatsQueryCountTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AttemptRepository attemptRepository;
    @Autowired private AnswerRepository answerRepository;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ToeicTestRepository toeicTestRepository;
    @Autowired private TestPartRepository testPartRepository;
    @Autowired private TestQuestionRepository testQuestionRepository;
    @Autowired private QuestionGroupRepository questionGroupRepository;
    @Autowired private EntityManagerFactory entityManagerFactory;

    private Long firstQuestionId;
    private Long secondQuestionId;

    @BeforeEach
    void seed() {
        testQuestionRepository.deleteAll();
        testPartRepository.deleteAll();
        toeicTestRepository.deleteAll();
        questionGroupRepository.deleteAll();
        questionRepository.deleteAll();
        firstQuestionId = questionRepository.save(new Question("Part 5", "One.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
        secondQuestionId = questionRepository.save(new Question("Part 5", "Two.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
    }

    private Long registerUser(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated());
        return userRepository.findByEmailIgnoreCase(email).orElseThrow().getId();
    }

    private String login(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/login").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    /** Submitted Part 5 attempts, each with the first question right and the second one wrong. */
    private void addSubmittedAttempts(Long userId, int count) {
        for (int i = 0; i < count; i++) {
            Attempt attempt = attemptRepository.save(new Attempt(userId, AttemptType.PART_PRACTICE, "Part 5",
                    AttemptStatus.SUBMITTED, Instant.now()));
            answerRepository.save(answer(attempt.getId(), firstQuestionId, "A", true));
            answerRepository.save(answer(attempt.getId(), secondQuestionId, "B", false));
        }
    }

    private Answer answer(Long attemptId, Long questionId, String option, boolean correct) {
        Answer answer = new Answer(attemptId, questionId, option);
        answer.setIsCorrect(correct);
        answer.setAnsweredAt(Instant.now());
        return answer;
    }

    private long statementsForPartStats(String token) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mockMvc.perform(get("/attempts/part-stats").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        return statistics.getPrepareStatementCount();
    }

    @Test
    void partStats_runsTheSameNumberOfStatements_whateverTheNumberOfAttempts() throws Exception {
        Long fewUser = registerUser("stats-few@example.com");
        Long manyUser = registerUser("stats-many@example.com");
        addSubmittedAttempts(fewUser, 1);
        addSubmittedAttempts(manyUser, 6);

        long withOneAttempt = statementsForPartStats(login("stats-few@example.com"));
        long withSixAttempts = statementsForPartStats(login("stats-many@example.com"));

        assertEquals(withOneAttempt, withSixAttempts,
                "statements with 1 attempt: " + withOneAttempt + ", with 6 attempts: " + withSixAttempts);
    }

    // Invariant: the statistics themselves must not change.
    @Test
    void partStats_stillSumsCorrectAndTotalAcrossAttempts() throws Exception {
        Long userId = registerUser("stats-result@example.com");
        addSubmittedAttempts(userId, 3);

        mockMvc.perform(get("/attempts/part-stats").header("Authorization", "Bearer " + login("stats-result@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.attemptsCounted").value(3))
                .andExpect(jsonPath("$.parts.length()").value(1))
                .andExpect(jsonPath("$.parts[0].part").value("Part 5"))
                .andExpect(jsonPath("$.parts[0].correct").value(3))
                .andExpect(jsonPath("$.parts[0].total").value(6))
                .andExpect(jsonPath("$.parts[0].accuracyPercent").value(50));
    }
}
