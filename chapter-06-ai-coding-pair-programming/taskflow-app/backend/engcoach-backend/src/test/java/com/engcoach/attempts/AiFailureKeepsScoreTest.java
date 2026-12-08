package com.engcoach.attempts;

import com.engcoach.parts.Question;
import com.engcoach.parts.QuestionRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * P8.3, AI failure. Risk K3 (an AI failure blocks or changes scoring): test N6.
 *
 * Expected result: feature-specification.md section 6 and the approved S8b decision #4: grading never depends on
 * the AI. Whatever the provider does (5xx, 429, an empty content array, a body that is not JSON), submit still
 * answers 200 with the same score and answers, the explanation of each wrong answer is UNAVAILABLE, and the retry
 * endpoint fills it in once the provider is back, without touching the score.
 *
 * A local fake "Anthropic" server (the pattern of ExplanationTimeoutTest) stands in for the provider, so no test
 * reaches the real API. Every fixture question has the correct option "A".
 */
@SpringBootTest
@AutoConfigureMockMvc
class AiFailureKeepsScoreTest {

    enum ProviderMode { SERVER_ERROR_500, RATE_LIMITED_429, EMPTY_CONTENT, MALFORMED_JSON, HEALTHY }

    private static final HttpServer FAKE_AI = startFakeAi();
    private static final AtomicInteger HITS = new AtomicInteger();
    private static volatile ProviderMode mode = ProviderMode.HEALTHY;

    private static HttpServer startFakeAi() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.setExecutor(Executors.newCachedThreadPool());
            server.createContext("/v1/messages", exchange -> {
                HITS.incrementAndGet();
                exchange.getRequestBody().readAllBytes();
                int status = 200;
                String body = "{\"content\":[{\"type\":\"text\",\"text\":\"Because.\"}]}";
                switch (mode) {
                    case SERVER_ERROR_500 -> { status = 500; body = "{\"error\":\"boom\"}"; }
                    case RATE_LIMITED_429 -> { status = 429; body = "{\"error\":\"rate limited\"}"; }
                    case EMPTY_CONTENT -> body = "{\"content\":[]}";
                    case MALFORMED_JSON -> body = "{not json";
                    case HEALTHY -> { }
                }
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
                exchange.close();
            });
            server.start();
            return server;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void aiProperties(DynamicPropertyRegistry registry) {
        registry.add("engcoach.anthropic.api-key", () -> "test-key");
        registry.add("engcoach.anthropic.base-url", () -> "http://127.0.0.1:" + FAKE_AI.getAddress().getPort());
        registry.add("engcoach.anthropic.timeout", () -> "2s");
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private QuestionRepository questionRepository;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void reset() {
        questionRepository.deleteAll();
        HITS.set(0);
        mode = ProviderMode.HEALTHY;
    }

    private String registerAndGetToken(String email) throws Exception {
        String body = objectMapper.writeValueAsString(Map.of("email", email, "password", "correct-horse-battery"));
        String response = mockMvc.perform(post("/auth/register").contentType("application/json").content(body))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).get("accessToken").asText();
    }

    private Long question(String prompt) {
        return questionRepository.save(new Question("Part 5", prompt, "[\"A\",\"B\",\"C\",\"D\"]", "A")).getId();
    }

    private JsonNode answerOf(JsonNode graded, long questionId) {
        for (JsonNode answer : graded.get("answers")) {
            if (answer.get("questionId").asLong() == questionId) {
                return answer;
            }
        }
        throw new AssertionError("no answer for question " + questionId + " in " + graded);
    }

    private JsonNode readJson(String path, String token) throws Exception {
        String body = mockMvc.perform(get(path).header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body);
    }

    @ParameterizedTest
    @EnumSource(value = ProviderMode.class, names = {"SERVER_ERROR_500", "RATE_LIMITED_429", "EMPTY_CONTENT", "MALFORMED_JSON"})
    void submit_whenTheProviderFails_stillGrades_andRetryAfterRecoveryExplainsWithoutChangingTheScore(ProviderMode failure)
            throws Exception {
        String token = registerAndGetToken("ai-failure-" + failure.name().toLowerCase() + "@example.com");
        Long rightQuestion = question("Right");
        Long wrongQuestion1 = question("Wrong 1");
        Long wrongQuestion2 = question("Wrong 2");
        String start = mockMvc.perform(post("/attempts").header("Authorization", "Bearer " + token)
                        .contentType("application/json")
                        .content(objectMapper.writeValueAsString(Map.of("type", "PART_PRACTICE", "part", "Part 5"))))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long attemptId = objectMapper.readTree(start).get("id").asLong();
        Map<Long, String> choices = Map.of(rightQuestion, "A", wrongQuestion1, "B", wrongQuestion2, "C");
        for (Map.Entry<Long, String> choice : choices.entrySet()) {
            mockMvc.perform(put("/attempts/" + attemptId + "/answers/" + choice.getKey())
                            .header("Authorization", "Bearer " + token).contentType("application/json")
                            .content(objectMapper.writeValueAsString(Map.of("chosenOption", choice.getValue()))))
                    .andExpect(status().isOk());
        }

        mode = failure;
        String submitted = mockMvc.perform(post("/attempts/" + attemptId + "/submit")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode graded = objectMapper.readTree(submitted);

        // Graded as usual, and the failure really did reach the fake provider (once per wrong answer).
        assertEquals(2, HITS.get(), "each wrong answer should have asked the fake provider once");
        assertEquals("SUBMITTED", graded.get("status").asText());
        assertEquals(1, graded.get("score").asInt());
        assertEquals(3, graded.get("totalQuestions").asInt());
        assertTrue(answerOf(graded, rightQuestion).get("isCorrect").asBoolean());
        for (Long wrong : new Long[] {wrongQuestion1, wrongQuestion2}) {
            assertFalse(answerOf(graded, wrong).get("isCorrect").asBoolean());
            assertEquals("UNAVAILABLE", answerOf(graded, wrong).get("explanationStatus").asText());
            assertTrue(answerOf(graded, wrong).get("explanationText").isNull());
        }

        // Retrying while the provider is still failing keeps the answer UNAVAILABLE and changes nothing else.
        mockMvc.perform(post("/attempts/" + attemptId + "/answers/" + wrongQuestion1 + "/retry-explanation")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        assertEquals(1, readJson("/attempts/" + attemptId + "/result", token).get("score").asInt());

        // The provider recovers: retry fills in one explanation; the other stays UNAVAILABLE; the score is unchanged.
        mode = ProviderMode.HEALTHY;
        String retried = mockMvc.perform(post("/attempts/" + attemptId + "/answers/" + wrongQuestion1 + "/retry-explanation")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertEquals("OK", objectMapper.readTree(retried).get("explanationStatus").asText());
        assertEquals("Because.", objectMapper.readTree(retried).get("explanationText").asText());

        JsonNode result = readJson("/attempts/" + attemptId + "/result", token);
        assertEquals(1, result.get("score").asInt());
        assertEquals(3, result.get("totalQuestions").asInt());
        assertEquals("OK", answerOf(result, wrongQuestion1).get("explanationStatus").asText());
        assertEquals("UNAVAILABLE", answerOf(result, wrongQuestion2).get("explanationStatus").asText());
        assertTrue(answerOf(result, rightQuestion).get("isCorrect").asBoolean());
    }
}
