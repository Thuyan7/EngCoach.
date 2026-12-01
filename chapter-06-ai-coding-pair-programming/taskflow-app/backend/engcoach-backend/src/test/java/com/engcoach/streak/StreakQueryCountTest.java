package com.engcoach.streak;

import com.engcoach.attempts.Answer;
import com.engcoach.attempts.AnswerRepository;
import com.engcoach.attempts.Attempt;
import com.engcoach.attempts.AttemptStatus;
import com.engcoach.attempts.AttemptType;
import com.engcoach.attempts.AttemptRepository;
import com.engcoach.auth.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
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
 * P7.3 / finding R9: GET /streak must run a fixed number of SQL statements,
 * however many attempts the learner has (it used to run one extra query per attempt).
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
class StreakQueryCountTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UserRepository userRepository;
    @Autowired private AttemptRepository attemptRepository;
    @Autowired private AnswerRepository answerRepository;
    @Autowired private EntityManagerFactory entityManagerFactory;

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

    private void addAttemptsWithOneAnswerEach(Long userId, int count, long questionIdBase) {
        for (int i = 0; i < count; i++) {
            Attempt attempt = attemptRepository.save(new Attempt(userId, AttemptType.PART_PRACTICE, "Part 5",
                    AttemptStatus.SUBMITTED, Instant.now()));
            Answer answer = new Answer(attempt.getId(), questionIdBase + i, "A");
            answer.setAnsweredAt(Instant.now());
            answerRepository.save(answer);
        }
    }

    /** Number of SQL statements one GET /streak runs. */
    private long statementsForStreakRequest(String token) throws Exception {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        mockMvc.perform(get("/streak").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studiedToday").value(true));
        return statistics.getPrepareStatementCount();
    }

    @Test
    void streak_runsTheSameNumberOfStatements_whatever_theNumberOfAttempts() throws Exception {
        Long fewUser = registerUser("r9-few@example.com");
        Long manyUser = registerUser("r9-many@example.com");
        addAttemptsWithOneAnswerEach(fewUser, 1, 8000);
        addAttemptsWithOneAnswerEach(manyUser, 6, 9000);

        long withOneAttempt = statementsForStreakRequest(login("r9-few@example.com"));
        long withSixAttempts = statementsForStreakRequest(login("r9-many@example.com"));

        assertEquals(withOneAttempt, withSixAttempts,
                "statements with 1 attempt: " + withOneAttempt + ", with 6 attempts: " + withSixAttempts);
    }

    // Invariant: the streak result itself must not change.
    @Test
    void streak_stillCountsEveryDayWithAnAnswer() throws Exception {
        Long userId = registerUser("r9-result@example.com");
        addAttemptsWithOneAnswerEach(userId, 3, 7000);

        mockMvc.perform(get("/streak").header("Authorization", "Bearer " + login("r9-result@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studiedToday").value(true))
                .andExpect(jsonPath("$.currentStreak").value(1));
    }
}
