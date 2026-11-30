package com.engcoach.contract;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * P7.3 / finding L2: openapi.yaml is the API contract, so it must list exactly the endpoints the backend
 * serves and the attempt types it accepts. The endpoints are read from Spring's own handler mappings, so a
 * new or removed controller method makes this test fail until the contract is updated.
 */
@SpringBootTest
class OpenApiContractTest {

    private static final Path SPEC = Path.of(
            "../../../../chapter-05-ai-for-software-design-architecture/design/openapi.yaml");
    private static final List<String> HTTP_METHODS = List.of("get", "put", "post", "delete", "patch");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadSpec() throws IOException {
        try (Reader reader = Files.newBufferedReader(SPEC)) {
            return new Yaml().load(reader);
        }
    }

    @SuppressWarnings("unchecked")
    private Set<String> specEndpoints() throws IOException {
        Set<String> endpoints = new TreeSet<>();
        Map<String, Map<String, Object>> paths = (Map<String, Map<String, Object>>) loadSpec().get("paths");
        paths.forEach((path, operations) -> operations.keySet().stream()
                .filter(HTTP_METHODS::contains)
                .forEach(method -> endpoints.add(method.toUpperCase() + " " + path)));
        return endpoints;
    }

    private Set<String> codeEndpoints() {
        Set<String> endpoints = new TreeSet<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            if (!entry.getValue().getBeanType().getName().startsWith("com.engcoach")) continue;
            Set<String> patterns = entry.getKey().getPathPatternsCondition().getPatternValues();
            entry.getKey().getMethodsCondition().getMethods()
                    .forEach(method -> patterns.forEach(pattern -> endpoints.add(method.name() + " " + pattern)));
        }
        return endpoints;
    }

    @Test
    void everyEndpointOfTheBackendIsInTheContract() throws IOException {
        Set<String> missing = codeEndpoints();
        missing.removeAll(specEndpoints());

        assertThat(missing).as("served by the backend but missing from openapi.yaml").isEmpty();
    }

    @Test
    void everyEndpointOfTheContractExistsInTheBackend() throws IOException {
        Set<String> extra = specEndpoints();
        extra.removeAll(codeEndpoints());

        assertThat(extra).as("in openapi.yaml but not served by the backend").isEmpty();
    }

    // AttemptsService.startAttempt accepts exactly these types.
    @Test
    @SuppressWarnings("unchecked")
    void startAttemptListsEveryAcceptedType() throws IOException {
        Map<String, Object> paths = (Map<String, Object>) loadSpec().get("paths");
        Map<String, Object> post = (Map<String, Object>) ((Map<String, Object>) paths.get("/attempts")).get("post");
        Map<String, Object> schema = (Map<String, Object>) ((Map<String, Object>) ((Map<String, Object>)
                ((Map<String, Object>) post.get("requestBody")).get("content")).get("application/json")).get("schema");
        Map<String, Object> type = (Map<String, Object>) ((Map<String, Object>) schema.get("properties")).get("type");

        assertThat((List<String>) type.get("enum"))
                .containsExactlyInAnyOrder("PART_PRACTICE", "MOCK_TEST", "TEST", "MISTAKE_PRACTICE");
    }
}
