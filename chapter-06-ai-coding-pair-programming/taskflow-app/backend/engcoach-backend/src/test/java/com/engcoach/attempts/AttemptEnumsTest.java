package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding P1 (refactor): attempt type and status become enums. Nothing visible may change: the database
 * keeps the same plain text values in plain varchar columns, the JSON keeps the same names, and a type name that
 * is not exactly one of the four is still rejected with 422.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AttemptEnumsTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private QuestionRepository questionRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void seed() {
        if (questionRepository.count() == 0) {
            questionRepository.save(new Question("Part 5", "Pick one.", "[\"A\",\"B\",\"C\",\"D\"]", "A"));
        }
    }

    private String token(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    @Test
    void attemptTypeIsParsedFromItsExactName() {
        assertEquals(AttemptType.PART_PRACTICE, AttemptType.parse("PART_PRACTICE"));
        assertEquals(AttemptType.MOCK_TEST, AttemptType.parse("MOCK_TEST"));
        assertEquals(AttemptType.TEST, AttemptType.parse("TEST"));
        assertEquals(AttemptType.MISTAKE_PRACTICE, AttemptType.parse("MISTAKE_PRACTICE"));
        assertNull(AttemptType.parse("mock_test"));
        assertNull(AttemptType.parse("PRACTICE"));
        assertNull(AttemptType.parse(null));
    }

    // Invariant: the columns stay plain varchar (Hibernate would otherwise create a database ENUM column).
    @Test
    void typeAndStatusColumnsStayPlainText() {
        for (String column : new String[] {"TYPE", "STATUS"}) {
            String dataType = jdbcTemplate.queryForObject(
                    "SELECT DATA_TYPE FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME = 'ATTEMPTS' AND COLUMN_NAME = ?",
                    String.class, column);
            assertEquals("CHARACTER VARYING", dataType, "attempts." + column);
        }
    }

    // Invariant: stored values and JSON names are the same strings as before.
    @Test
    void storedValuesAndJsonKeepTheSameNames() throws Exception {
        String token = token("p1-values@example.com");

        String response = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"type\":\"PART_PRACTICE\",\"part\":\"Part 5\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("PART_PRACTICE"))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(response).get("id").asLong();

        assertEquals("PART_PRACTICE", jdbcTemplate.queryForObject("SELECT type FROM attempts WHERE id = ?", String.class, id));
        assertEquals("IN_PROGRESS", jdbcTemplate.queryForObject("SELECT status FROM attempts WHERE id = ?", String.class, id));

        mockMvc.perform(post("/attempts/" + id + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUBMITTED"));
        assertEquals("SUBMITTED", jdbcTemplate.queryForObject("SELECT status FROM attempts WHERE id = ?", String.class, id));
    }

    // Invariant: an unknown type, even a lower-case spelling of a real one, is still 422.
    @Test
    void anUnknownOrLowerCaseTypeIsStillRejectedWith422() throws Exception {
        String token = token("p1-unknown@example.com");

        for (String type : new String[] {"mock_test", "PRACTICE", "Test"}) {
            mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                            .contentType("application/json").content("{\"type\":\"" + type + "\"}"))
                    .andExpect(status().isUnprocessableEntity());
        }
    }
}
