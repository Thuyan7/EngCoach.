package com.engcoach.attempts;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * P8.3, AI failure. Risk K3: test N7, the guard that makes "no test calls the real AI" checkable (gate G9).
 *
 * Rule: in the default test configuration the Anthropic key is blank (the service then makes no network call at
 * all); a test may set a key only together with a base URL that points at a local fake. Two checks:
 * 1. the default test context has a blank key, which also catches a key leaking in through an environment
 *    variable or a test resource;
 * 2. no test source sets an API key without also pointing the base URL at 127.0.0.1.
 *
 * Limit: the second check reads source text, so it catches the usual way of setting the properties
 * (DynamicPropertySource, TestPropertySource, a properties file) but not a key built at run time.
 */
@SpringBootTest
class NoRealAiCallGuardTest {

    private static final Path TEST_SOURCES = Path.of("src/test");

    @Autowired private Environment environment;

    @Test
    void defaultTestConfiguration_hasNoAnthropicKey() {
        assertEquals("", environment.getProperty("engcoach.anthropic.api-key", "").trim(),
                "the default test context must not hold an Anthropic key");
    }

    @Test
    void anyTestThatSetsAnApiKey_alsoPointsTheBaseUrlAtALocalFake() throws IOException {
        List<String> offenders = new ArrayList<>();
        try (Stream<Path> files = Files.walk(TEST_SOURCES)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.equals("NoRealAiCallGuardTest.java")
                        || !(name.endsWith(".java") || name.endsWith(".yml") || name.endsWith(".yaml")
                        || name.endsWith(".properties"))) {
                    continue;
                }
                String text = Files.readString(file);
                boolean setsKey = text.contains("anthropic.api-key") || text.contains("anthropic.apiKey");
                boolean pointsAtLocalFake = text.contains("anthropic.base-url") && text.contains("127.0.0.1");
                if (setsKey && !pointsAtLocalFake) {
                    offenders.add(file.toString());
                }
            }
        }
        assertTrue(offenders.isEmpty(), "test files that set an Anthropic key without a local fake base URL: " + offenders);
    }
}
