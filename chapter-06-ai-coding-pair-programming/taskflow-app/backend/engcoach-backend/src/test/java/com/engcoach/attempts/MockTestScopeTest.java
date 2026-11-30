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
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P7.3 / finding R8: a MOCK_TEST must run on one fixed Test (the published Test with the smallest id),
 * not on the whole question bank. Its questions, its total and the answers it accepts all come from that Test.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MockTestScopeTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private QuestionRepository questionRepository;
    @Autowired private ToeicTestRepository toeicTestRepository;
    @Autowired private TestPartRepository testPartRepository;
    @Autowired private TestQuestionRepository testQuestionRepository;
    @Autowired private QuestionGroupRepository questionGroupRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void clean() {
        testQuestionRepository.deleteAll();
        testPartRepository.deleteAll();
        toeicTestRepository.deleteAll();
        questionGroupRepository.deleteAll();
        questionRepository.deleteAll();
    }

    private String token(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private Long question(String part) {
        return questionRepository.save(new Question(part, "Prompt.", "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
    }

    private Long test(String title, boolean published, Long... questionIds) {
        ToeicTest test = toeicTestRepository.save(new ToeicTest(title, "Fixture", published));
        testPartRepository.save(new TestPart(test.getId(), "Part 5", 1, 7200, 5));
        int order = 1;
        for (Long questionId : questionIds) {
            testQuestionRepository.save(new TestQuestion(test.getId(), questionId, null, order++));
        }
        return test.getId();
    }

    private long startMock(String token) throws Exception {
        String response = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"type\":\"MOCK_TEST\"}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("id").asLong();
    }

    @Test
    void detail_listsOnlyTheQuestionsOfTheTest_notTheWholeBank() throws Exception {
        String token = token("r8-detail@example.com");
        Long inTest1 = question("Part 5");
        Long inTest2 = question("Part 5");
        question("Part 5"); // in the bank, not in the Test
        test("Mock", true, inTest1, inTest2);

        long attemptId = startMock(token);

        mockMvc.perform(get("/attempts/" + attemptId).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions.length()").value(2))
                .andExpect(jsonPath("$.questions[0].id").value(inTest1))
                .andExpect(jsonPath("$.questions[1].id").value(inTest2));
    }

    @Test
    void submit_totalIsTheSizeOfTheTest_notTheBank() throws Exception {
        String token = token("r8-submit@example.com");
        Long inTest1 = question("Part 5");
        Long inTest2 = question("Part 5");
        question("Part 5");
        question("Part 5");
        test("Mock", true, inTest1, inTest2);
        long attemptId = startMock(token);

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + inTest1)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content("{\"chosenOption\":\"A\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/attempts/" + attemptId + "/submit").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(1))
                .andExpect(jsonPath("$.totalQuestions").value(2));
    }

    @Test
    void saveAnswer_forAQuestionOutsideTheTest_isRejected() throws Exception {
        String token = token("r8-outside@example.com");
        Long inTest = question("Part 5");
        Long outside = question("Part 5");
        test("Mock", true, inTest);
        long attemptId = startMock(token);

        mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + outside)
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content("{\"chosenOption\":\"A\"}"))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void mockTest_usesThePublishedTestWithTheSmallestId() throws Exception {
        String token = token("r8-smallest@example.com");
        Long draftQuestion = question("Part 5");
        Long firstQuestion = question("Part 5");
        Long laterQuestion = question("Part 5");
        test("Draft", false, draftQuestion);
        test("First published", true, firstQuestion);
        test("Later published", true, laterQuestion);

        long attemptId = startMock(token);

        mockMvc.perform(get("/attempts/" + attemptId).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.questions.length()").value(1))
                .andExpect(jsonPath("$.questions[0].id").value(firstQuestion));
    }

    // Invariant: still the existing 422 when nothing can be started.
    @Test
    void startMock_withQuestionsButNoPublishedTest_returns422() throws Exception {
        String token = token("r8-nopublished@example.com");
        Long onlyInDraft = question("Part 5");
        test("Draft", false, onlyInDraft);

        mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"type\":\"MOCK_TEST\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    // Invariant: resuming and the 2-hour limit are unchanged.
    @Test
    void startMock_twice_resumesTheSameAttemptWithTheTwoHourLimit() throws Exception {
        String token = token("r8-resume@example.com");
        test("Mock", true, question("Part 5"));

        long first = startMock(token);
        long second = startMock(token);

        org.junit.jupiter.api.Assertions.assertEquals(first, second);
        mockMvc.perform(get("/attempts/" + first).header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.remainingSeconds").value(org.hamcrest.Matchers.greaterThan(7000)));
    }
}
