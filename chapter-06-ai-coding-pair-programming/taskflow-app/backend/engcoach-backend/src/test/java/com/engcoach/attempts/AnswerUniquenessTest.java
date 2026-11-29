package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding R6: there must be at most one answer row per (attempt, question),
 * enforced by the database. When two saves race and the loser hits the constraint,
 * the loser must update the existing row instead of failing or duplicating it.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AnswerUniquenessTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private QuestionRepository questionRepository;

    @SpyBean
    private AnswerRepository answerRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void clearQuestions() {
        questionRepository.deleteAll();
    }

    @Test
    void database_rejectsASecondAnswerForTheSameAttemptAndQuestion() {
        Answer first = new Answer(910001L, 910002L, "A");
        first.setAnsweredAt(java.time.Instant.now());
        answerRepository.saveAndFlush(first);

        Answer duplicate = new Answer(910001L, 910002L, "B");
        duplicate.setAnsweredAt(java.time.Instant.now());
        assertThrows(DataIntegrityViolationException.class, () -> answerRepository.saveAndFlush(duplicate));
    }

    @Test
    void saveAnswer_losingTheRace_updatesTheExistingRowInsteadOfDuplicatingIt() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", "r6-race@example.com", "password", "correct-horse-battery"));
        String registered = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(registered).get("accessToken").asText();
        Long questionId = questionRepository.save(new Question("Part 5", "Pick one.",
                "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
        String started = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("type", "PART_PRACTICE", "part", "Part 5"))))
                .andReturn().getResponse().getContentAsString();
        long attemptId = objectMapper.readTree(started).get("id").asLong();

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + questionId)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", "A"))))
                .andExpect(status().isOk());
        Answer existing = answerRepository.findByAttemptIdAndQuestionId(attemptId, questionId).orElseThrow();

        // The racing request's first lookup does not see the winner's row yet; a second lookup does.
        doReturn(Optional.empty(), Optional.of(existing))
                .when(answerRepository).findByAttemptIdAndQuestionId(attemptId, questionId);

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + questionId)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("chosenOption", "B"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.chosenOption").value("B"));

        List<Answer> rows = answerRepository.findByAttemptId(attemptId);
        assertEquals(1, rows.size(), "there must still be exactly one row for this attempt and question");
        assertEquals("B", rows.get(0).getChosenOption());
    }
}
